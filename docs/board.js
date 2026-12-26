// The puzzle on the start page: White mates in one with Qh5xf7. The position is in the HTML, so
// the page is complete without this script.
{
  const board = document.querySelector('.board');
  const say = document.querySelector('.say');
  const again = document.querySelector('.again');
  const text = say.dataset;
  const start = board.innerHTML;
  let from = null;
  let solved = false;

  const clear = () => {
    for (const b of board.querySelectorAll('.on, .bad')) b.classList.remove('on', 'bad');
    from = null;
  };

  board.addEventListener('click', event => {
    const square = event.target.closest('button');
    if (!square || solved) return;
    if (square.dataset.p?.startsWith('w')) {
      const same = square === from;
      clear();
      if (!same) {
        from = square;
        square.classList.add('on');
      }
      return;
    }
    if (!from) return;
    const tried = from;
    if (tried.id === 'h5' && square.id === 'f7') {
      square.replaceChildren(tried.firstElementChild);
      square.setAttribute('aria-label', 'f7, ' + tried.getAttribute('aria-label').split(', ')[1]);
      tried.setAttribute('aria-label', 'h5');
      square.classList.add('on');
      solved = true;
      say.textContent = text.done;
      again.hidden = false;
    } else {
      clear();
      tried.classList.add('bad');
      say.textContent = text.wrong;
    }
  });

  again.addEventListener('click', () => {
    board.innerHTML = start;
    from = null;
    solved = false;
    say.textContent = text.task;
    again.hidden = true;
    board.querySelector('#h5').focus();
  });
}
