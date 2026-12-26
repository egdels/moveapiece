# Aide de MoveAPiece

MoveAPiece démarre directement une partie. Tout ce qui peut se régler se
trouve dans la boîte de dialogue Nouvelle partie, et l’application s’en
souvient pour la prochaine fois.

## Jouer

- **Nouvelle partie** (le premier bouton) choisit l’adversaire :
  Stockfish, Maia, une deuxième personne devant le même écran,
  l’Entraînement d’ouvertures, les Problèmes ou les Finales. Vous y choisissez aussi
  la couleur, et dans l’application Android aussi la force.
- **Stockfish** joue avec une force Elo de 1320 à 3190. **Maia** joue
  comme un joueur humain du classement choisi, de 800 à 2400, erreurs
  comprises. Dans l’application de bureau, la force se règle avec le
  curseur à côté de l’échiquier, aussi en cours de partie.
- Nouvelle partie propose aussi une **pendule**, contre Stockfish ou
  Maia et pour deux joueurs : 5, 10 ou 30 minutes, ou 15 minutes plus 10
  secondes par coup. Contre un programme, votre temps court à partir de
  votre premier coup chaque fois que c’est à vous de jouer, aussi dans
  une position antérieure ; la pendule du programme court pendant qu’il
  réfléchit. Pendant que vous jouez son coup sur un échiquier connecté,
  les deux pendules restent arrêtées jusqu’à 5
  secondes ; ensuite la vôtre tourne, que le coup soit joué ou non. Avec une pendule, Maia réfléchit plus
  longtemps aux coups difficiles qu’aux coups évidents, comme le font les humains, et plus vite quand le temps presse. Entre deux joueurs, la pendule démarre avec le premier
  coup des Blancs et s’arrête dans une position antérieure. Elle
  s’arrête aussi tant que l’app n’est pas au premier plan (dans
  l’application de bureau : tant que sa fenêtre est réduite). Qui n’a
  plus de temps perd, sauf si l’autre camp n’a plus de quoi mater :
  c’est alors nulle. « Sans pendule », le réglage par défaut, joue comme
  avant.
- Pour jouer, touchez ou cliquez une pièce, puis sa case d’arrivée ;
  dans l’application de bureau, vous pouvez aussi l’y faire glisser. Un
  pion qui atteint la dernière rangée demande en quelle pièce il se transforme ; dans l’application de
  bureau, une touche choisit aussi : la lettre de la pièce, comme dans
  l’historique ou en anglais, ou Entrée pour une dame.
- **Annuler le coup** et **Rétablir le coup** parcourent les coups ;
  contre un moteur, Annuler reprend votre coup et sa réponse ensemble.
  **Retourner l’échiquier** inverse l’échiquier.
- Touchez ou cliquez un coup dans l’historique des coups pour voir
  exactement cette position ; le coup est marqué dans la liste. Si c’est
  à vous de jouer, vous pouvez continuer à partir de là. Contre Stockfish
  ou Maia, une position où c’est à l’adversaire de jouer est seulement
  affichée : continuez avec Rétablir le coup ou un autre coup de
  l’historique.
- Tant qu’une position antérieure est sur l’échiquier, la ligne d’état
  l’indique ; un coup joué là supprime les coups suivants. Dans
  l’application de bureau, les flèches gauche et droite parcourent les
  coups, et Cmd+Z, Cmd+Maj+Z et Cmd+N (Ctrl sous Windows et Linux)
  correspondent à Annuler, Rétablir et Nouvelle partie.
- Quand l’évaluation est activée, elle figure à côté de chaque ligne de
  l’historique. Après une analyse, chaque ligne a son évaluation et les
  coups relevés portent leur signe (?!, ?, ??).
- L’historique, le rapport, les indices et les noms d’ouvertures notent
  les coups avec les lettres de pièces R, D, T, F, C ; les fichiers PGN
  gardent les lettres anglaises.

## Aide pendant la partie

- **Indice** marque le meilleur coup sur l’échiquier. Sous les boutons,
  il cite d’autres coups presque aussi bons, s’il y en a. Quand
  l’évaluation est activée, chacun porte son évaluation du point de vue
  des Blancs, un mat sous la forme `#3`.
- Quand l’évaluation est activée, après chacun de vos coups contre un
  moteur, un coup faible est signalé comme imprécision, erreur ou gaffe,
  avec la perte en pions.
- **Afficher l’évaluation** montre l’appréciation de la position par le
  moteur, en pions, du point de vue des Blancs : un plus est bon pour les
  Blancs. Elle est désactivée par défaut.
- **Analyser la partie** dans le menu (les trois points) examine une
  partie coup par coup et liste les erreurs : les vôtres contre
  Stockfish ou Maia, sinon celles des deux camps. Si la partie a suivi
  une ligne de l’Entraînement d’ouvertures – poursuivie depuis un
  entraînement ou non –, le rapport nomme la ligne et son dernier coup,
  ne note pas ces coups et dit où est venue votre première erreur après
  la ligne, ou qu’il n’y en a pas eu : connaissez-vous seulement les
  coups, ou aussi la suite ? Pendant l’analyse, l’échiquier, Annuler,
  Rétablir et l’historique attendent. Touchez ou cliquez sa progression
  sous les boutons pour l’arrêter (dans l’application de bureau, Échap
  aussi).
- **S’entraîner sur les erreurs** dans ce rapport présente chacune de vos
  erreurs et gaffes comme un problème : la position avant le dernier coup
  de l’adversaire, ce coup, puis vous trouvez un meilleur coup que le vôtre ; une erreur au
  premier coup de la partie part de la position initiale, à vous de
  jouer. L’un des trois meilleurs coups du moteur compte aussi s’il est à
  moins d’un demi-pion du meilleur, de même que tout coup qui fait mat.
  Contre Stockfish ou Maia, seules vos propres erreurs sont travaillées ;
  dans une partie à deux ou une partie importée, celles des deux camps.
  **Indice** et **Voir la solution** fonctionnent comme pour les
  problèmes, et rien ne compte pour le classement de problèmes. Après une
  résolution sans erreur, l’erreur suivante arrive toute seule ; **Erreur
  suivante** passe à la suite à tout moment, et sur la dernière, **Retour
  à la partie** remet la partie telle qu’elle était. Nouvelle partie et
  Importer un PGN mettent fin à l’entraînement. Fermer l’application y
  met fin aussi ; une partie encore en cours est conservée. Un échiquier
  électronique n’est pas utilisé ici : on joue à l’écran, et l’échiquier
  reste en veille pendant ce temps.
- Dans le rapport, **évitable** signale une erreur là où la plupart des
  joueurs trouvent un bon coup, **difficile à voir** une erreur que peu
  de joueurs auraient évitée. Sans mention, elle se situe entre les
  deux, ou il n’y a pas d’estimation claire. Maia l’estime d’après la
  façon dont on joue sur Lichess : dans une partie contre Maia, pour des
  joueurs de son classement, sinon pour des joueurs classés 1500 sur
  Lichess. L’entraînement commence par les erreurs évitables ; dans
  chaque groupe, celles commises alors qu’un camp avait déjà une grande avance
  viennent en dernier. Après une solution, il indique le plus souvent
  combien de joueurs trouvent un bon coup à cet endroit. Rien de tout
  cela en Chess960.

## Ouvertures

- L’**Entraînement d’ouvertures** dans Nouvelle partie fait travailler
  l’une de 20 ouvertures connues. L’application joue l’autre camp et
  n’accepte que la bonne réponse ; avec « Afficher une suggestion de
  coup », elle marque cette réponse. À la fin, vous pouvez recommencer la
  ligne, en choisir une autre ou continuer librement.
- Chaque ouverture a plusieurs variantes. Si **Jouer les variantes** y
  est coché, chaque départ en prend une,
  différente de la précédente, et la nomme dès que le choix de l’autre
  camp est sur l’échiquier. Il n’y a toujours qu’un seul bon coup pour
  vous dans chaque position. Les variantes dépendent de la couleur que
  vous travaillez : avec les Blancs vous rencontrez les choix des Noirs,
  avec les Noirs ceux des Blancs.
- Si **L’adversaire peut quitter la ligne (Maia)** y est coché, l’autre
  camp joue comme un adversaire humain : une fois l’ouverture sur
  l’échiquier, Maia, au classement choisi pour elle en dernier, joue
  parfois un autre coup courant que celui de la ligne. Une note le
  signale et la partie continue contre Maia ; Annuler le coup fonctionne
  alors comme dans toute partie contre Maia. Nouvelle partie propose de
  nouveau la ligne. La fréquence dépend de l’ouverture et du classement.
- L’application retient à quel point vous connaissez une ligne. Un
  passage compte s’il est joué jusqu’au bout sans suggestion de coup :
  trois de suite sans erreur, et la ligne est acquise. Un mauvais coup ou un coup joué pour vous avec Rétablir le coup fait repartir le compte ; reprendre un coup avec Annuler le coup, non. Sans échiquier électronique, un mauvais coup joué à
  l’écran est montré brièvement puis repris. Le dialogue de fin dit
  comment le passage a compté, ou pourquoi il n’a pas compté : un passage repris après un redémarrage alors que vous aviez déjà joué, ou rejoué après avoir compté, ne compte pas. Avec les variantes, les lignes pas encore
  acquises reviennent plus souvent. Sur un échiquier électronique, une
  pièce mal posée apparaît comme un écart et n’est pas une erreur.
- **Progression** dans le menu montre votre classement de problèmes et,
  pour chaque ouverture et chaque couleur, si sa ligne principale est
  acquise – ou, si vous jouez les variantes, combien d’entre elles le
  sont –, ainsi que les finales réussies. Chacun de ces
  éléments peut y être réinitialisé.
- La **Bibliothèque d’ouvertures** dans le menu montre chaque ouverture
  coup par coup, sans partie, avec ses variantes au choix. Sa recherche trouve aussi les
  variantes, par leur nom dans la langue de l’application ou en
  anglais, et ouvre l’ouverture sur la variante trouvée.

## Problèmes

- **Problèmes** dans Nouvelle partie propose des problèmes tactiques :
  des positions de vraies parties dans lesquelles un coup ou une courte
  suite gagne du matériel ou fait mat. Le problème décide de la couleur
  que vous jouez.
- L’adversaire joue en premier ; son coup est marqué sur l’échiquier.
  Trouvez ensuite le meilleur coup pour votre camp. Si la solution
  compte plusieurs coups, l’application répond à chaque bon coup jusqu’à
  ce que le problème soit résolu. Tout coup qui fait mat le résout, même
  si la solution enregistrée mate autrement.
- Un mauvais coup est montré brièvement puis repris ; réessayez.
- **Indice** marque la pièce qui doit jouer. **Voir la solution** joue
  le reste de la solution coup par coup.
- Votre **classement de problèmes** commence à 1200 et s’affiche à côté
  du classement du problème. Résoudre un problème sans mauvais coup,
  indice ni solution le fait monter ; sinon il baisse, et les problèmes
  plus difficiles comptent davantage. Les premiers problèmes comptent le
  plus, si bien que le classement trouve en général votre niveau en
  quelques problèmes. Le problème suivant est choisi près de votre
  classement ; les problèmes joués récemment ne reviennent pas de sitôt.
  Passer au problème suivant avant d’en avoir résolu un compte comme
  non résolu ; la variation de votre classement reste visible sur le
  problème suivant. Quitter un problème non résolu pour une partie ou
  l’entraîneur ne compte pas : le problème attend, sans être classé, et
  revient quand vous relancez les problèmes, même après un
  redémarrage.
- Si les problèmes restent trop faciles ou trop difficiles, rendez-les
  **Plus facile** ou **Plus difficile** que votre classement dans
  Nouvelle partie, d’environ 300 points ; **Normal** est la valeur par
  défaut. Votre classement compte de la même façon : un problème plus
  difficile résolu rapporte simplement davantage.
- Après une résolution sans erreur, le problème suivant arrive tout seul.
  Sinon, la position reste affichée jusqu’à ce que vous appuyiez sur
  **Problème suivant**.
- Annuler le coup, l’évaluation et les indices du moteur sont désactivés
  pendant les problèmes. Les échiquiers électroniques ne sont pas encore
  utilisés pour les problèmes ; résolvez-les à l’écran. Le bouton NEW
  GAME d’un Chessnut lance le problème suivant ; tant qu’un problème
  n’est pas résolu, appuyez deux fois.
- Quand l’application est fermée, un problème en cours est conservé ;
  après un problème terminé, le prochain démarrage continue avec un
  nouveau problème. Les quelque 20 000 problèmes proviennent de la base
  de problèmes libre de Lichess.

## Finales

- **Finales** dans Nouvelle partie met en place une position d’une
  finale élémentaire, que vous jouez contre Stockfish à pleine force. La
  position décide de votre couleur ; c’est à vous de jouer.
- Choisissez la finale dans la même fenêtre, dans la liste qui apparaît
  avec le choix Finales. Il y en a dix :
  dame contre roi, tour contre roi, roi et pion (gagner, et tenir la
  nulle contre eux), dame contre un pion en septième (gagner, et tenir la
  nulle avec le pion), la position de Lucena et celle de Philidor, deux
  fous contre roi, et fou et cavalier contre roi.
- La ligne d’état dit ce qu’il faut faire : mater le roi, gagner la
  finale ou tenir la nulle. Une finale à gagner est réussie quand
  l’adversaire est mat ou n’a plus que son roi contre votre dame ou votre
  tour et ne peut pas la prendre. La nulle est tenue quand la partie est
  nulle, ou quand vous avez joué 30 coups et que Stockfish, avec sa
  réponse au dernier, ne voit pas de gain ; s’il en voit un, la finale
  continue. Une nulle là où il fallait gagner, être maté ou n’avoir plus
  que le roi contre une dame ou une tour que vous ne pouvez pas prendre
  la termine comme non réussie.
- Les mats partent chaque fois d’une nouvelle position tirée au hasard ;
  les autres finales d’une position connue, déplacée sur l’échiquier, en
  miroir ou avec les couleurs inversées.
- **Réessayer** remet la même position, dès qu’un coup a été joué.
  **Nouvelle position** met en place une autre position de la même
  finale. Pour une autre finale, choisissez-la dans Nouvelle partie.
  Annuler fonctionne aussi une fois la finale terminée.
- Une finale réussie une fois est cochée dans la liste ; **Progression**
  dans le menu montre les dix et peut réinitialiser les coches.
- L’indice montre aussi dans une finale le coup de Stockfish. Une finale
  réussie avec un indice n’est pas cochée ; **Réessayer** ou **Nouvelle
  position** repart sans indice.
- L’évaluation et l’analyse de la partie sont désactivées dans une
  finale. Si vous commencez une partie ou fermez
  l’application, la finale est conservée et revient telle qu’elle était
  quand vous choisissez de nouveau Finales.

## Chess960

- Avec **Chess960** dans Nouvelle partie, chaque partie commence à
  partir de l’une des 960 positions de départ, tirée au hasard : les
  pièces de la première rangée sont mélangées, de la même façon pour les
  deux camps, et les pions sont à leur place habituelle. Cela fonctionne
  contre Stockfish, Maia ou une deuxième personne ; l’application
  affiche le numéro de la position.
- Maia n’a appris que sur des parties d’échecs classiques. En Chess960,
  Maia joue nettement plus faiblement que le classement choisi ; un
  classement plus élevé reste toutefois plus fort qu’un classement plus
  bas.
- Pour roquer, placez le roi sur sa propre tour. Roi et tour se
  retrouvent alors comme aux échecs classiques : en g1 et f1 ou en c1 et
  d1. Si aucun coup ordinaire du roi ne mène en g1 ou c1, vous pouvez
  aussi y placer le roi directement.
  Quand vous sélectionnez le roi, la tour porte elle
  aussi un point vert : il indique le roque, pas la prise de votre
  propre pièce.
- Sur un échiquier électronique, installez les pièces comme à l’écran ;
  tant qu’elles ne correspondent pas, les cases différentes s’allument.
  Roquez comme le recommandent les règles de la FIDE : soulevez le roi,
  déplacez la tour, posez le roi. Si roi et tour ne font qu’échanger
  leurs cases, le Pegasus ne voit pas la différence ; jouez ce roque à
  l’écran.

## Enregistrer et charger des parties

- **Exporter en PGN** dans le menu transmet la partie entière au format
  PGN, que lisent les autres programmes d’échecs, même quand une position
  antérieure est sur l’échiquier : sous Android à l’application de votre
  choix, sur ordinateur sous forme de fichier. Sous Android,
  **Enregistrer le PGN dans un fichier** l’enregistre à l’endroit de votre
  choix. Une partie importée garde ses joueurs, son événement, sa date et
  son résultat.
- **Importer un PGN** ouvre un fichier PGN ; si une partie est en cours,
  l’application demande d’abord, car la partie importée la remplace. Si
  le fichier contient plusieurs parties, choisissez-en une. La partie est
  chargée à son dernier coup ; Annuler le coup la parcourt à rebours, et
  vous pouvez reprendre le jeu à tout moment. Un fichier dont la position
  ne peut pas être jouée, par exemple sans roi ou avec plus de pièces qu’une partie ne peut en
  produire, est refusé avec une note.
- Les coups en notation longue (e2-e4) et les fichiers ne contenant
  que des coups, sans en-têtes, sont lus aussi. Une partie dont un
  commentaire ou une variante n’est jamais fermé est lue jusqu’à ce
  point, et une note le signale.

## Échiquiers électroniques

MoveAPiece fonctionne avec le DGT Pegasus et les Chessnut Air, Air+, Pro
et Go via Bluetooth, ainsi qu’avec les DGT e-Board classiques via USB ou
Bluetooth.

- Allumez l’échiquier et appuyez sur le bouton de l’échiquier (à côté
  d’Indice). Choisissez votre échiquier dans la liste ; l’application en
  reconnaît le type toute seule. Sous Android, autorisez l’accès
  Bluetooth lorsqu’il est demandé ; si le Bluetooth est désactivé,
  l’application propose de l’activer.
- Les coups joués sur l’échiquier apparaissent à l’écran, et la réponse
  de l’adversaire s’allume sur l’échiquier : jouez-la là. Vous pouvez
  toujours jouer à l’écran en même temps.
- Si les pièces ne correspondent pas à la partie, une note indique les
  cases et les LED les montrent. Le coup de l’application attend que
  l’échiquier soit correct.
- **Pegasus** : l’échiquier détecte seulement qu’une case est occupée,
  pas par quelle pièce. Les promotions se choisissent à l’écran. Si une
  prise n’est pas claire, soulevez brièvement la pièce sur la case
  d’arrivée.
  Une position mise en place sur l’échiquier peut être reprise dans
  l’application Android par une photo : choisissez « Reprendre la
  position de l’échiquier » dans le menu ou touchez la note qui apparaît,
  et photographiez l’échiquier de biais, en entier dans l’image. Comparez
  chaque pièce de la position lue avec l’échiquier, touchez une case pour
  la changer, puis confirmez. La
  photo est lue sur votre appareil et n’est pas conservée.
- **Chessnut** : l’échiquier reconnaît chaque pièce. Une position mise en
  place sur l’échiquier peut être reprise : touchez ou cliquez la note
  qui apparaît. Le bouton NEW GAME de l’échiquier lance une nouvelle
  partie ; pendant une partie, appuyez deux fois.
- **DGT e-Board** (USB ou Bluetooth) : l’échiquier reconnaît chaque pièce
  ; une position mise en place dessus peut être reprise comme sur un
  Chessnut. Il n’a pas de LED : la réponse de l’adversaire et les cases à
  corriger s’affichent à l’écran. Sous Android, une DGT3000 ou une DGT XL reliée au câble de l’échiquier
  affiche en plus les temps de la partie et la réponse de l’adversaire
  jusqu’à ce qu’elle soit jouée sur l’échiquier : réglez la DGT3000 sur
  l’option 25 et allumez-la avant de connecter l’échiquier ou de
  commencer une nouvelle partie. Le temps des Blancs est à gauche ;
  c’est la pendule de l’application qui décide : un coup joué sur l’échiquier la bascule, le levier et les boutons de la pendule ne font rien. Sous Android, branchez un
  échiquier USB (avec un adaptateur OTG) et autorisez MoveAPiece à
  l’utiliser ; le bouton de l’échiquier s’y connecte alors directement. Un
  échiquier Bluetooth s’appaire une fois dans les réglages Bluetooth
  d’Android et apparaît ensuite en haut de la liste. Un échiquier USB
  avec un Chessconnect Adapter (chessconnect.de/chessconnect-adapter) sur son port n’a pas besoin de câble vers
  l’appareil ou l’ordinateur : dans les deux applis, l’adaptateur apparaît en haut de la liste
  sous le nom « Chessconnect Adapter ». Sur ordinateur, les
  deux types apparaissent en haut de la liste. Sous Linux, votre
  utilisateur doit faire partie du groupe `dialout`, et un échiquier
  Bluetooth a besoin d’une liaison `rfcomm`.
- Appuyez à nouveau sur le bouton de l’échiquier pour le déconnecter.

## Bon à savoir

- MoveAPiece fonctionne entièrement hors ligne et ne collecte aucune
  donnée ; la politique de confidentialité se trouve dans le menu, sous
  « À propos de MoveAPiece ».
- Si Stockfish s’arrête, il est relancé de lui-même ; s’il s’arrête
  encore, la ligne d’état le dit, et votre prochain coup, Annuler le
  coup ou Nouvelle partie réessaie.
- Quand l’application est fermée, une partie, un entraînement ou un
  problème en cours est conservé ; après un terminé, le prochain
  démarrage commence avec votre dernier choix dans Nouvelle partie.
- L’application est un logiciel libre sous licence GPL. Le code source,
  les versions et le suivi des tickets pour les questions et les
  rapports de bogues se trouvent sur github.com/egdels/moveapiece.
- Le site web est egdels.github.io/moveapiece (en anglais). « À propos de
  MoveAPiece » dans le menu y mène, ainsi qu’au suivi des tickets, à la
  politique de confidentialité et aux licences, et indique la version ;
  dans l’application Android de Google Play, on peut aussi y noter
  l’application.
