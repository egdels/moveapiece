#!/usr/bin/env python3
# Copyright (C) 2026 Christian Kierdorf
# SPDX-License-Identifier: GPL-3.0-or-later
"""Converts the Maia-3 5M PyTorch checkpoint to the NCNN model the Android app bundles.

Needs a checkout of https://github.com/CSSLab/maia3 (pass it with --maia3-repo)
and the packages from requirements.txt next to this script. See
MAIA_PROVENANCE.md for the pinned revisions and checksums.

    python export_ncnn.py --maia3-repo ../maia3 --out maia3-5m

writes maia3-5m.ncnn.param (the layers) and maia3-5m.ncnn.bin (the weights).

NCNN cannot run the network as the reference implementation writes it: its
converter leaves operations behind that NCNN has no layer for. So the network
is written out again here from the same weights, with the same inputs and
outputs as the ONNX file of export_onnx.py, in operations NCNN has:

- the attention is spelled out (three projections, the bias matrix added
  before the softmax) instead of torch.nn.MultiheadAttention with a mask;
- the bias matrix comes from one matrix product with the shared weight
  instead of an einsum;
- the two rating embeddings are folded into the first projection, which is
  linear in them;
- the 256 promotion slots are cut out of the move matrix in one piece instead
  of being picked one by one.

The rewritten network is compared with the original in PyTorch, and the NCNN
model with the original again, on the positions export_onnx.py uses; the
largest difference of a logit is printed and the script fails above 1e-3.
The weights are stored and computed in single precision.
"""

import argparse
import copy
import hashlib
import math
import random
import shutil
import subprocess
import sys
import tempfile
from collections import deque
from pathlib import Path

import numpy as np

from export_onnx import ELOS, FIXED_LINES, MODEL, RANDOM_GAMES, RANDOM_PLIES

RATING_LIMIT = 5000.0


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--maia3-repo", required=True, help="checkout of CSSLab/maia3")
    parser.add_argument("--model", default=MODEL, help="Maia-3 model name")
    parser.add_argument("--out", default="maia3-5m", help="path of the model without .ncnn.param/.ncnn.bin")
    parser.add_argument("--pnnx", default=None, help="the pnnx converter (default: next to python, else on the PATH)")
    return parser.parse_args()


def sha256(path):
    with open(path, "rb") as handle:
        return hashlib.sha256(handle.read()).hexdigest()


def find_pnnx(given):
    if given:
        return given
    beside = Path(sys.executable).with_name("pnnx")
    found = str(beside) if beside.exists() else shutil.which("pnnx")
    if not found:
        raise SystemExit("pnnx not found; install requirements.txt or pass --pnnx")
    return found


def build(model, torch):
    """The network of `model` in operations NCNN has; same weights, inputs and outputs."""
    nn = torch.nn
    F = torch.nn.functional
    cfg = model.cfg
    if not cfg.use_gab or cfg.include_time_info:
        raise SystemExit("this script covers the Maia-3 networks with the generated attention bias and no clock input")

    def linear(weight, bias=None):
        layer = nn.Linear(weight.shape[1], weight.shape[0], bias=bias is not None)
        layer.weight.data = weight.detach().clone()
        if bias is not None:
            layer.bias.data = bias.detach().clone()
        return layer

    class RMSNorm(nn.Module):
        """torch.nn.RMSNorm spelled out; the converter recognises it as NCNN's layer."""

        def __init__(self, source):
            super().__init__()
            self.weight = nn.Parameter(source.weight.detach().clone())
            self.eps = source.eps if source.eps is not None else torch.finfo(torch.float32).eps

        def forward(self, x):
            return x * torch.rsqrt(x.pow(2).mean(dim=-1, keepdim=True) + self.eps) * self.weight

    class Attention(nn.Module):
        def __init__(self, source):
            super().__init__()
            mha = source.mha
            width = mha.embed_dim
            self.heads = mha.num_heads
            self.head_width = width // self.heads
            self.width = width
            self.generated = source.gen_size
            weight, bias = mha.in_proj_weight, mha.in_proj_bias

            def part(i):
                return linear(weight[i * width : (i + 1) * width], None if bias is None else bias[i * width : (i + 1) * width])

            self.query, self.key, self.value = part(0), part(1), part(2)
            self.out = linear(mha.out_proj.weight, mha.out_proj.bias)
            self.sm1 = copy.deepcopy(source.sm1) if source.sm1 is not None else None
            self.sm2 = copy.deepcopy(source.sm2)
            self.ln1 = copy.deepcopy(source.ln1)
            self.sm3 = copy.deepcopy(source.sm3)
            self.ln2 = copy.deepcopy(source.ln2)
            self.scale = 1.0 / math.sqrt(self.head_width)

        def forward(self, x, bias_weight):
            y = self.sm1(x).reshape(1, -1) if self.sm1 is not None else x.mean(dim=1)
            y = self.ln1(F.gelu(self.sm2(y)))
            y = self.ln2(F.gelu(self.sm3(y))).reshape(1, self.heads, self.generated)
            bias = torch.matmul(y, bias_weight).reshape(1, self.heads, 64, 64)
            shape = (1, 64, self.heads, self.head_width)
            q = self.query(x).reshape(shape).permute(0, 2, 1, 3)
            k = self.key(x).reshape(shape).permute(0, 2, 3, 1)
            v = self.value(x).reshape(shape).permute(0, 2, 1, 3)
            weights = torch.softmax(torch.matmul(q, k) * self.scale + bias, dim=-1)
            return self.out(torch.matmul(weights, v).permute(0, 2, 1, 3).reshape(1, 64, self.width))

    class Block(nn.Module):
        def __init__(self, source):
            super().__init__()
            self.attention = Attention(source.self_attn)
            self.linear1 = copy.deepcopy(source.linear1)
            self.linear2 = copy.deepcopy(source.linear2)

            def norm(layer):
                return RMSNorm(layer) if isinstance(layer, nn.RMSNorm) else copy.deepcopy(layer)

            self.norm1, self.norm2 = norm(source.norm1), norm(source.norm2)
            self.gelu = cfg.activation.lower() == "gelu"

        def forward(self, x, bias_weight):
            x = self.norm1(x + self.attention(x, bias_weight))
            hidden = self.linear1(x)
            hidden = F.gelu(hidden) if self.gelu else F.relu(hidden)
            return self.norm2(x + self.linear2(hidden))

    class Network(nn.Module):
        def __init__(self):
            super().__init__()
            planes = 12 * cfg.history
            emb = cfg.dim_emb
            weight = model.token_projection.weight.detach()
            self.planes = planes
            self.tokens = linear(weight[:, :planes], model.token_projection.bias)
            # A rating r gives the embedding high + r/5000 * (low - high), and the projection is
            # linear in it: what it adds to every square is a constant plus the rating times a
            # second constant, for each side.
            low = model.elo_embedding_low.weight.detach()[0]
            high = model.elo_embedding_high.weight.detach()[0]
            own, other = weight[:, planes : planes + emb], weight[:, planes + emb : planes + 2 * emb]
            position = model.abs_pe.bias.detach() if hasattr(model, "abs_pe") else torch.zeros(64, weight.shape[0])
            self.register_buffer("base", (position + own @ high + other @ high).reshape(1, 64, -1).clone())
            self.register_buffer("per_own_rating", (own @ (low - high)).reshape(1, 1, -1).clone())
            self.register_buffer("per_other_rating", (other @ (low - high)).reshape(1, 1, -1).clone())
            # One copy for all blocks, as in the original.
            self.register_buffer(
                "bias_weight", model.gab_shared_weight.detach().t().reshape(1, cfg.gab_gen_size, 64 * 64).clone()
            )
            self.blocks = nn.ModuleList([Block(b) for b in model.transformer.layers])
            self.norm = copy.deepcopy(model.transformer.norm)
            self.last_ln = copy.deepcopy(model.last_ln)
            self.value_hidden = copy.deepcopy(model.fc_value_hid)
            self.value = copy.deepcopy(model.fc_value)
            self.square_from = copy.deepcopy(model.proj_sq_from)
            self.square_to = copy.deepcopy(model.proj_sq_to)
            self.promotion = copy.deepcopy(model.promo_bias_proj)
            self.root = math.sqrt(cfg.head_hid_dim)

        def forward(self, tokens, self_elo, oppo_elo):
            own = torch.clamp(self_elo, 0, RATING_LIMIT) / RATING_LIMIT
            other = torch.clamp(oppo_elo, 0, RATING_LIMIT) / RATING_LIMIT
            x = self.tokens(tokens[:, :, : self.planes]) + self.base
            x = x + own.reshape(1, 1, 1) * self.per_own_rating + other.reshape(1, 1, 1) * self.per_other_rating
            for block in self.blocks:
                x = block(x, self.bias_weight)
            x = self.norm(x)
            sq_from, sq_to = self.square_from(x), self.square_to(x)
            scores = torch.matmul(sq_from, sq_to.permute(0, 2, 1)) / self.root
            # From the seventh rank (squares 48-55) to the eighth (56-63), for queen, rook, bishop
            # and knight: the order of the original's three loops.
            promotions = scores[:, 48:56, 56:64].unsqueeze(-1) + (self.promotion(sq_to[:, 56:64, :]) * self.root).unsqueeze(1)
            policy = torch.cat([scores.reshape(1, 64 * 64), promotions.reshape(1, 256)], dim=1)
            pooled = self.last_ln(x.mean(dim=1))
            return policy, self.value(F.relu(self.value_hidden(pooled)))

    return Network().eval()


def main():
    args = parse_args()
    sys.path.insert(0, args.maia3_repo)

    import chess
    import torch
    from maia3.dataset import get_historical_tokens, tokenize_board
    from maia3.model_registry import resolve_checkpoint_path
    from maia3.uci import load_model, parse_args as maia3_args

    cfg = maia3_args(["--model", args.model, "--device", "cpu", "--no-use-amp"])
    cfg.checkpoint_path = resolve_checkpoint_path(
        cfg.model_spec,
        checkpoint_filename=cfg.checkpoint_filename,
        cache_dir=cfg.cache_dir,
        revision=cfg.revision,
        local_files_only=cfg.local_files_only,
        force_download=cfg.force_download,
        token=cfg.hf_token,
    )
    print(f"checkpoint {cfg.checkpoint_path}\n  sha256 {sha256(cfg.checkpoint_path)}")
    model = load_model(cfg)
    network = build(model, torch)

    def tokens_after(line):
        board = chess.Board()
        history = deque(maxlen=cfg.history)
        history.append(tokenize_board(board))
        for uci in line.split():
            board.push_uci(uci)
            history.append(tokenize_board(board))
        return get_historical_tokens(history, cfg, base=0.0, inc=0.0, clk_left_before=0.0, clk_ponder=0.0).unsqueeze(0)

    # The positions of export_onnx.py.
    rng = random.Random(20261003)
    lines = list(FIXED_LINES)
    for _ in range(RANDOM_GAMES):
        board = chess.Board()
        played = []
        for _ in range(RANDOM_PLIES):
            if board.is_game_over():
                break
            move = rng.choice(list(board.legal_moves))
            board.push(move)
            played.append(move.uci())
            if len(played) % 4 == 0:
                lines.append(" ".join(played))
    # The two ratings differ in half of the cases: the app gives both sides the same one, the
    # network has an input for each.
    cases = [(tokens_after(line), float(elo), float(ELOS[(i + j) % len(ELOS)] if j % 2 else elo))
             for i, line in enumerate(lines) for j, elo in enumerate(ELOS)]

    def original(tokens, own, other):
        with torch.no_grad():
            policy, wdl, _ = model(tokens, torch.tensor([own]), torch.tensor([other]))
        return policy[0].numpy(), wdl[0].numpy()

    references = [original(*case) for case in cases]
    worst = 0.0
    with torch.no_grad():
        for (tokens, own, other), (policy, wdl) in zip(cases, references):
            new_policy, new_wdl = network(tokens, torch.tensor([own]), torch.tensor([other]))
            worst = max(worst, float(np.abs(new_policy[0].numpy() - policy).max()), float(np.abs(new_wdl[0].numpy() - wdl).max()))
    print(f"largest logit difference original vs rewritten network (PyTorch): {worst:.2e}")
    if worst > 1e-3:
        raise SystemExit("the rewritten network does not reproduce the original")

    out = Path(args.out)
    with tempfile.TemporaryDirectory() as tmp:
        traced = Path(tmp) / "maia.pt"
        with torch.no_grad():
            torch.jit.trace(network, (cases[0][0], torch.tensor([1500.0]), torch.tensor([1500.0]))).save(str(traced))
        # fp16=0: weights in single precision.
        subprocess.run(
            [find_pnnx(args.pnnx), traced.name, "inputshape=[1,64,97],[1],[1]", "fp16=0"],
            cwd=tmp, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )
        for suffix in (".ncnn.param", ".ncnn.bin"):
            shutil.copyfile(Path(tmp) / f"maia{suffix}", f"{out}{suffix}")

    import ncnn

    net = ncnn.Net()
    net.opt.use_fp16_packed = net.opt.use_fp16_storage = net.opt.use_fp16_arithmetic = False
    net.opt.num_threads = 1
    if net.load_param(f"{out}.ncnn.param") != 0 or net.load_model(f"{out}.ncnn.bin") != 0:
        raise SystemExit("NCNN cannot load the converted model")
    worst = 0.0
    for (tokens, own, other), (policy, wdl) in zip(cases, references):
        extractor = net.create_extractor()
        extractor.input("in0", ncnn.Mat(tokens[0].numpy()).clone())
        extractor.input("in1", ncnn.Mat(np.array([own], np.float32)).clone())
        extractor.input("in2", ncnn.Mat(np.array([other], np.float32)).clone())
        status_policy, ncnn_policy = extractor.extract("out0")
        status_wdl, ncnn_wdl = extractor.extract("out1")
        if status_policy != 0 or status_wdl != 0:
            raise SystemExit("NCNN cannot run the converted model")
        ncnn_policy, ncnn_wdl = np.array(ncnn_policy).ravel(), np.array(ncnn_wdl).ravel()
        if ncnn_policy.argmax() != policy.argmax():
            raise SystemExit("the NCNN model prefers another move than the original")
        worst = max(worst, float(np.abs(ncnn_policy - policy).max()), float(np.abs(ncnn_wdl - wdl).max()))
    print(f"largest logit difference original (PyTorch) vs NCNN model: {worst:.2e} over {len(cases)} cases")
    if worst > 1e-3:
        raise SystemExit("the NCNN model does not reproduce the original")
    for suffix in (".ncnn.param", ".ncnn.bin"):
        print(f"wrote {out}{suffix}\n  sha256 {sha256(f'{out}{suffix}')}")


if __name__ == "__main__":
    main()
