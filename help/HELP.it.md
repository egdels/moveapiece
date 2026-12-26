# Guida di MoveAPiece

MoveAPiece parte subito con una partita. Tutto ciò che si può scegliere
si trova nella finestra Nuova partita, e l’app lo ricorda per la volta
successiva.

## Giocare

- **Nuova partita** (il primo pulsante) sceglie l’avversario: Stockfish,
  Maia, una seconda persona allo stesso schermo, l’Allenamento aperture,
  i Problemi o i Finali. Lì scegli anche il colore, e nell’app Android anche la
  forza.
- **Stockfish** gioca con una forza Elo da 1320 a 3190. **Maia** gioca
  come un giocatore umano con il punteggio scelto, da 800 a 2400, errori
  compresi. Nell’applicazione desktop la forza si imposta con il cursore
  accanto alla scacchiera, anche durante la partita.
- Nuova partita offre anche un **orologio**, contro Stockfish o Maia e
  per due giocatori: 5, 10 o 30 minuti, oppure 15 minuti più 10 secondi
  a mossa. Contro un programma il tuo tempo scorre dalla tua prima mossa
  ogni volta che tocca a te, anche in una posizione precedente;
  l’orologio del programma scorre mentre pensa. Mentre esegui la sua
  mossa su una scacchiera collegata, entrambi gli orologi restano fermi fino a 5
  secondi; poi scorre il tuo, che la mossa sia fatta o no.
  Con l’orologio Maia pensa più a lungo alle mosse difficili che a
  quelle chiare, come fanno le persone, e più in fretta quando il tempo stringe. Tra due giocatori l’orologio
  parte con la prima mossa del Bianco e si ferma in una posizione
  precedente. Si ferma anche mentre l’app non è in primo piano (nell’app
  desktop: mentre la sua finestra è ridotta a icona). Chi finisce il
  tempo perde, a meno che l’altra parte non abbia più materiale per dare
  matto: allora è patta. «Senza orologio», l’impostazione predefinita,
  gioca come prima.
- Per muovere, tocca o fai clic su un pezzo e poi sulla casa di arrivo;
  nell’app desktop puoi anche trascinarlo lì.
  Un pedone che raggiunge l’ultima traversa chiede in quale pezzo promuovere; nell’app desktop sceglie anche un
  tasto: la lettera del pezzo, come nella cronologia o in inglese,
  oppure Invio per una donna.
- **Annulla mossa** e **Ripristina mossa** scorrono le mosse; contro un
  motore, Annulla ritira la tua mossa e la sua risposta insieme. **Ruota
  scacchiera** capovolge la scacchiera.
- Tocca o fai clic su una mossa nella cronologia delle mosse per vedere
  esattamente quella posizione; la mossa è evidenziata nell’elenco. Se lì
  tocca a te, puoi continuare a giocare da quella posizione. Contro
  Stockfish o Maia, una posizione in cui tocca all’avversario viene solo
  mostrata: prosegui con Ripristina mossa o con un’altra mossa della
  cronologia.
- Finché sulla scacchiera c’è una posizione precedente, la riga di stato
  lo indica; una mossa fatta lì elimina le mosse successive.
  Nell’applicazione desktop le frecce sinistra e destra scorrono le
  mosse, e Cmd+Z, Cmd+Maiusc+Z e Cmd+N (Ctrl su Windows e Linux) sono
  Annulla, Ripristina e Nuova partita.
- Con la valutazione attiva, questa compare accanto a ogni riga della
  cronologia. Dopo un’analisi ogni riga ha la sua valutazione e le mosse
  segnalate portano il loro segno (?!, ?, ??).
- La cronologia, il rapporto, i suggerimenti e i nomi delle aperture
  scrivono le mosse con le lettere dei pezzi R, D, T, A, C; i file PGN
  mantengono le lettere inglesi.

## Aiuto durante la partita

- **Suggerimento** evidenzia la mossa migliore sulla scacchiera. Sotto i
  pulsanti elenca altre mosse quasi altrettanto buone, se ce ne sono. Con
  la valutazione attiva, ognuna mostra la sua valutazione dal punto di
  vista del Bianco, un matto come `#3`.
- Con la valutazione attiva, dopo ogni tua mossa contro un motore, una
  mossa debole viene indicata come imprecisione, errore o errore grave,
  con la perdita in pedoni.
- **Mostra valutazione** mostra il giudizio del motore sulla posizione,
  in pedoni, dal punto di vista del Bianco: un più è buono per il Bianco.
  È disattivata per impostazione predefinita.
- **Analizza partita** nel menu (i tre puntini) esamina una partita
  mossa per mossa ed elenca gli errori: i tuoi contro Stockfish o Maia,
  altrimenti quelli di entrambe le parti. Se la partita ha seguito una
  linea dell’Allenamento aperture – proseguita da un allenamento o no –,
  il rapporto nomina la linea e la sua ultima mossa, non valuta quelle
  mosse e dice dove è arrivato il tuo primo errore dopo la linea, o che
  non ce n’è stato nessuno: se conosci solo le mosse o sai anche come
  proseguire. Mentre è in corso, la scacchiera, Annulla, Ripristina e la
  cronologia aspettano; tocca o fai clic sul suo avanzamento sotto i
  pulsanti per interromperla (nell’app desktop anche Esc).
- **Esercitarsi sugli errori** in quel rapporto propone ognuno dei tuoi errori
  ed errori gravi come un problema: la posizione prima dell’ultima mossa
  dell’avversario, quella mossa, poi trovi una mossa migliore della tua; un errore alla prima mossa
  della partita parte dalla posizione iniziale, con te al tratto.
  Conta anche una delle tre migliori mosse del motore se è a meno di
  mezzo pedone dalla migliore, così come qualsiasi mossa che dà matto.
  Contro Stockfish o Maia si esercitano solo i tuoi errori; in una
  partita giocata in due o importata, quelli di entrambe le parti.
  **Suggerimento** e **Mostra soluzione** funzionano come nei problemi, e
  nulla conta per il punteggio problemi. Dopo una soluzione pulita
  l’errore successivo arriva da solo; **Errore successivo** va avanti in
  qualsiasi momento, e sull’ultimo **Torna alla partita** rimette la
  partita com’era. Nuova partita e Importa PGN terminano l’esercizio.
  Anche chiudere l’app lo termina; una partita ancora in corso viene
  conservata. Una scacchiera elettronica qui non viene usata: si gioca
  sullo schermo, e nel frattempo la scacchiera resta inattiva.
- Nel rapporto, **evitabile** segnala un errore dove la maggior parte
  dei giocatori trova una buona mossa, **difficile da vedere** uno che
  pochi avrebbero evitato. Senza indicazione sta nel mezzo, oppure non
  c’è una stima chiara. Maia lo stima in base a come si gioca su
  Lichess: in una partita contro Maia per giocatori con il punteggio di
  Maia, altrimenti per giocatori con punteggio 1500 su Lichess.
  L’esercizio comincia dagli errori evitabili; in ogni gruppo, quelli
  commessi quando una parte era già molto in vantaggio vengono per
  ultimi. Dopo una soluzione dice di solito quanti giocatori trovano lì
  una buona mossa. In Chess960 tutto questo manca.

## Aperture

- L’**Allenamento aperture** in Nuova partita esercita una di 20
  aperture note. L’app gioca l’altra parte e accetta solo la risposta
  giusta; con «Mostra suggerimento mossa» evidenzia quella risposta. Alla
  fine puoi ripetere la linea, sceglierne un’altra o continuare
  liberamente.
- Ogni apertura ha più varianti. Con **Gioca le varianti** spuntato lì,
  ogni avvio ne prende una, diversa dalla
  precedente, e la nomina appena la scelta dell’altra parte è sulla
  scacchiera. Per te resta una sola mossa giusta in ogni posizione. Le
  varianti dipendono dal colore che alleni: con il Bianco incontri le
  scelte del Nero, con il Nero quelle del Bianco.
- Con **L’avversario può uscire dalla linea (Maia)** spuntato lì,
  l’altra parte gioca come un avversario umano: una volta che l’apertura
  è sulla scacchiera, Maia, con il punteggio scelto per lei l’ultima volta,
  gioca a volte un’altra mossa comune invece di quella della linea. Una
  nota lo segnala e la partita prosegue contro Maia; Annulla mossa
  funziona allora come in ogni partita contro Maia. Nuova partita
  ripropone la linea. La frequenza dipende dall’apertura e dal punteggio.
- L’app ricorda quanto bene conosci una linea. Un passaggio conta se
  viene giocato fino alla fine senza suggerimento mossa: tre di fila
  senza errori, e la linea è acquisita. Una mossa sbagliata o una giocata per te con Ripristina mossa fa ripartire il conteggio; annullare una mossa con Annulla mossa no. Senza scacchiera elettronica, una mossa
  sbagliata sullo schermo viene mostrata per un attimo e ritirata. La
  finestra finale dice come ha contato il passaggio, o perché no: un passaggio ripreso dopo un riavvio quando avevi già mosso, o rigiocato dopo essere stato contato, non conta. Con le varianti, le
  linee non ancora acquisite escono più spesso. Su una scacchiera
  elettronica un pezzo messo sulla casa sbagliata appare come differenza
  e non è un errore.
- **Progressi** nel menu mostra il tuo punteggio problemi e, per ogni
  apertura e colore, se la sua linea principale è acquisita o, se giochi
  le varianti, quante di esse lo sono, oltre ai finali riusciti.
  Ognuno si può azzerare lì.
- La **Libreria delle aperture** nel menu mostra ogni apertura mossa per
  mossa, senza partita, con le sue varianti tra cui scegliere. La sua ricerca trova anche le
  varianti, per nome nella lingua dell’app o in inglese, e apre
  l’apertura sulla variante trovata.

## Problemi

- **Problemi** in Nuova partita propone problemi tattici: posizioni di
  partite vere in cui una mossa o una breve sequenza guadagna materiale o
  dà matto. È il problema a decidere quale colore giochi.
- Muove prima l’avversario; la sua mossa è evidenziata sulla scacchiera.
  Poi trova la mossa migliore per la tua parte. Se la soluzione ha più
  mosse, l’app risponde a ogni mossa giusta finché il problema è risolto.
  Qualsiasi mossa che dà matto lo risolve, anche se la soluzione salvata
  dà matto in un altro modo.
- Una mossa sbagliata viene mostrata per un attimo e ritirata; riprova.
- **Suggerimento** evidenzia il pezzo che deve muovere. **Mostra
  soluzione** gioca il resto della soluzione mossa per mossa.
- Il tuo **punteggio problemi** parte da 1200 e compare accanto al
  punteggio del problema. Risolvere un problema senza mosse sbagliate,
  suggerimenti o soluzione lo fa salire; altrimenti scende, e i problemi
  più difficili contano di più. I primi problemi contano più di tutti,
  così il punteggio di solito trova il tuo livello in pochi problemi. Il
  problema successivo viene scelto vicino al tuo punteggio; i problemi
  giocati di recente non tornano presto. Passare al problema successivo prima di averne risolto uno conta
  come non risolto; la variazione del tuo punteggio resta visibile sul
  problema successivo. Lasciare un problema irrisolto per una partita
  o l’allenatore non conta: il problema aspetta, senza punteggio, e
  torna quando riavvii i problemi, anche dopo aver chiuso l’app.
- Se i problemi restano troppo facili o troppo difficili, impostali
  **Più facile** o **Più difficile** rispetto al tuo punteggio in Nuova
  partita, di circa 300 punti; **Normale** è l’impostazione predefinita.
  Il tuo punteggio conta allo stesso modo: un problema più difficile
  risolto porta semplicemente di più.
- Dopo una soluzione pulita il problema successivo arriva da solo.
  Altrimenti la posizione resta sulla scacchiera finché non premi
  **Problema successivo**.
- Annulla mossa, la valutazione e i suggerimenti del motore sono
  disattivati durante i problemi. Le scacchiere elettroniche non sono
  ancora usate per i problemi; risolvili sullo schermo. Il pulsante NEW
  GAME di una Chessnut avvia il problema successivo; finché un problema
  non è risolto, premilo due volte.
- Quando l’app viene chiusa, un problema iniziato viene conservato; dopo
  un problema concluso, l’avvio successivo prosegue con un problema
  nuovo. I circa 20.000 problemi provengono dal database libero di
  problemi di Lichess.

## Finali

- **Finali** in Nuova partita propone una posizione di un finale
  elementare, che giochi contro Stockfish a piena forza. La posizione
  decide il tuo colore; tocca a te muovere.
- Scegli il finale nella stessa finestra, nell’elenco che compare
  scegliendo Finali. Sono dieci: donna contro
  re, torre contro re, re e pedone (vincere, e fare patta contro re e
  pedone), donna contro un pedone in settima (vincere, e fare patta con
  il pedone), la posizione di Lucena e quella di Philidor, due alfieri
  contro re, e alfiere e cavallo contro re.
- La riga di stato dice che cosa fare: dare matto al re, vincere il
  finale o fare patta. Un finale da vincere è riuscito quando
  l’avversario è matto o gli resta solo il re contro la tua donna o la
  tua torre e non può catturarla. La patta è raggiunta quando la partita
  finisce patta, o quando hai fatto 30 mosse e Stockfish, con la sua
  risposta all’ultima, non vede una vittoria; se la vede, il finale
  continua. Una patta dove bisognava vincere, prendere matto o restare
  con il solo re contro una donna o una torre che non puoi catturare lo
  termina come non riuscito.
- I matti partono ogni volta da una nuova posizione casuale; gli altri
  finali da una posizione nota, spostata sulla scacchiera, specchiata o
  con i colori scambiati.
- **Riprova** ripropone la stessa posizione, appena è stata giocata una
  mossa. **Nuova posizione** propone un’altra posizione dello stesso finale.
  Per un altro finale, sceglilo in Nuova partita. Annulla
  funziona anche a finale concluso.
- Un finale riuscito una volta è spuntato nell’elenco; **Progressi** nel
  menu li mostra tutti e dieci e può azzerare le spunte.
- Il suggerimento mostra anche in un finale la mossa di Stockfish. Un
  finale riuscito con un suggerimento non viene spuntato; **Riprova** o
  **Nuova posizione** riparte senza.
- La valutazione e l’analisi della partita sono disattivate in un
  finale. Se inizi una partita o chiudi l’app, il
  finale resta e torna com’era quando scegli di nuovo Finali.

## Chess960

- Con **Chess960** in Nuova partita, ogni partita inizia da una delle
  960 posizioni iniziali, scelta a caso: i pezzi della prima traversa
  sono mescolati, uguali per entrambi i colori, e i pedoni stanno come
  al solito. Funziona contro Stockfish, Maia o un’altra persona; l’app
  mostra il numero della posizione.
- Maia ha imparato solo da partite di scacchi normali. In Chess960 gioca
  in modo sensibilmente più debole rispetto al punteggio scelto; un
  punteggio più alto gioca comunque meglio di uno più basso.
- Per arroccare, muovi il re sulla propria torre. Re e torre si trovano
  poi come negli scacchi normali: su g1 e f1 oppure su c1 e d1. Se nessuna
  mossa normale del re porta su g1 o c1, puoi anche muovere il re
  direttamente lì.
  Quando selezioni il re, anche la torre mostra un punto
  verde: indica l’arrocco, non la cattura di un tuo pezzo.
- Su una scacchiera elettronica, disponi i pezzi come sullo schermo;
  finché non corrispondono, le case diverse si illuminano. Arrocca come
  raccomandano le regole FIDE: solleva il re, muovi la torre, posa il
  re. Se re e torre si scambiano soltanto le case, la Pegasus non nota la
  differenza; esegui quell’arrocco sullo schermo.

## Salvare e caricare partite

- **Esporta PGN** nel menu passa l’intera partita in formato PGN, quello
  letto dagli altri programmi di scacchi, anche mentre sulla scacchiera
  c’è una posizione precedente: su Android a un’app a tua scelta, sul
  desktop come file. Su Android, **Salva PGN come file** la salva nel
  posto che scegli. Una partita importata conserva giocatori, evento, data
  e risultato.
- **Importa PGN** apre un file PGN; se c’è una partita in corso, prima
  chiede conferma, perché la partita importata la sostituisce. Se il file
  contiene più partite, scegline una. La partita viene caricata
  all’ultima mossa; Annulla mossa la ripercorre all’indietro, e puoi
  continuare a giocare da qualsiasi punto. Un file la cui posizione non si
  può giocare, per esempio senza re o con più pezzi di quanti una partita possa
  produrne, viene rifiutato con una nota.
- Si leggono anche le mosse in notazione lunga (e2-e4) e i file con
  sole mosse, senza intestazioni. Una partita il cui commento o
  variante non viene mai chiuso è letta fino a quel punto, e una nota
  lo dice.

## Scacchiere elettroniche

MoveAPiece funziona con la DGT Pegasus e le Chessnut Air, Air+, Pro e Go
tramite Bluetooth, e con le classiche DGT e-Board tramite USB o Bluetooth.

- Accendi la scacchiera e premi il pulsante della scacchiera (accanto a
  Suggerimento). Scegli la tua scacchiera dall’elenco; l’app ne riconosce
  il tipo da sola. Su Android, consenti l’accesso Bluetooth quando
  richiesto; se il Bluetooth è spento, l’app chiede di accenderlo.
- Le mosse fatte sulla scacchiera compaiono sullo schermo, e la risposta
  dell’avversario si illumina sulla scacchiera: eseguila lì. Puoi
  continuare a muovere anche sullo schermo.
- Se i pezzi non corrispondono alla partita, una nota indica le case e i
  LED le mostrano. La mossa dell’app aspetta finché la scacchiera è a
  posto.
- **Pegasus**: la scacchiera rileva solo che una casa è occupata, non da
  quale pezzo. Le promozioni si scelgono sullo schermo. Se una cattura non
  è chiara, solleva brevemente il pezzo sulla casa di arrivo.
  Una posizione disposta sulla scacchiera può essere ripresa nell’app
  Android con una foto: scegli «Riprendi la posizione dalla scacchiera»
  nel menu o tocca la nota che compare, e fotografa la scacchiera di
  sbieco, tutta nell’immagine. Confronta ogni pezzo della posizione letta
  con la scacchiera, tocca una casa per cambiarlo e conferma. La foto viene letta sul tuo dispositivo e
  non viene conservata.
- **Chessnut**: la scacchiera riconosce ogni pezzo. Una posizione
  disposta sulla scacchiera può essere ripresa: tocca o fai clic sulla
  nota che compare. Il pulsante NEW GAME della scacchiera avvia una nuova
  partita; durante una partita, premilo due volte.
- **DGT e-Board** (USB o Bluetooth): la scacchiera riconosce ogni pezzo;
  una posizione disposta su di essa può essere ripresa come su una
  Chessnut. Non ha LED: la risposta dell’avversario e le case da sistemare
  compaiono sullo schermo. Su Android, un DGT3000 o un DGT XL collegato al cavo della scacchiera
  mostra anche i tempi della partita e la risposta dell’avversario
  finché non è sulla scacchiera: imposta il DGT3000 sull’opzione 25 e
  accendilo prima di collegare la scacchiera o di iniziare una nuova
  partita. Il tempo del Bianco è a sinistra; decide l’orologio dell’app: una mossa sulla scacchiera lo fa scattare, la leva e i pulsanti dell’orologio non fanno nulla. Su Android, collega una scacchiera USB
  (con un adattatore OTG) e consenti a MoveAPiece di usarla; il pulsante
  della scacchiera si collega poi direttamente. Una scacchiera Bluetooth
  si associa una volta nelle impostazioni Bluetooth di Android e poi
  compare in cima all’elenco. Una scacchiera USB con un Chessconnect
  Adapter (chessconnect.de/chessconnect-adapter) sulla sua porta non ha bisogno di un cavo verso il dispositivo o il computer:
  in entrambe le app l’adattatore compare in cima all’elenco come «Chessconnect
  Adapter». Sul computer, entrambi i tipi compaiono in
  cima all’elenco. Su Linux, il tuo utente deve far parte del gruppo
  `dialout`, e una scacchiera Bluetooth ha bisogno di un collegamento
  `rfcomm`.
- Premi di nuovo il pulsante della scacchiera per disconnetterla.

## Buono a sapersi

- MoveAPiece funziona completamente offline e non raccoglie dati;
  l’informativa sulla privacy è nel menu, in «Informazioni su MoveAPiece».
- Se Stockfish si ferma, viene riavviato da solo; se si ferma di
  nuovo, la riga di stato lo dice, e la tua prossima mossa, Annulla
  mossa o Nuova partita riprova.
- Quando l’app viene chiusa, una partita, un allenamento o un problema
  iniziato viene conservato; dopo uno concluso, l’avvio successivo
  comincia con l’ultima scelta fatta in Nuova partita.
- L’app è software libero sotto licenza GPL. Codice sorgente, versioni e
  il tracker delle segnalazioni per domande e bug sono su
  github.com/egdels/moveapiece.
- Il sito web è egdels.github.io/moveapiece (in inglese). «Informazioni su
  MoveAPiece» nel menu porta lì, al tracker delle segnalazioni,
  all’informativa sulla privacy e alle licenze, e indica la versione;
  nell’app Android di Google Play porta anche alla valutazione dell’app.
