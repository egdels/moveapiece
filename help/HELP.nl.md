# MoveAPiece Help

MoveAPiece begint meteen met een partij. Alles wat je kunt kiezen staat
in het venster Nieuwe partij, en de app onthoudt het voor de volgende keer.

## Spelen

- **Nieuwe partij** (de eerste knop) kiest de tegenstander: Stockfish, Maia,
  een tweede persoon aan hetzelfde scherm, de Openingstraining,
  Puzzels of Eindspelen. Daar kies je ook de kleur, in de Android-app ook de
  speelsterkte.
- **Stockfish** speelt met een Elo-sterkte van 1320 tot 3190. **Maia**
  speelt als een menselijke speler met de gekozen rating, van 800 tot
  2400, fouten inbegrepen. In de desktop-app stel je de sterkte in met de
  schuifregelaar naast het bord, ook tijdens de partij.
- Nieuwe partij biedt ook een **klok** aan, tegen Stockfish of Maia en
  voor twee spelers: 5, 10 of 30 minuten, of 15 minuten plus 10 seconden
  per zet. Tegen een programma loopt je tijd vanaf je eerste zet zodra
  je aan zet bent, ook in een eerdere stelling; de klok van het
  programma loopt terwijl het nadenkt. Terwijl je zijn zet op een
  verbonden bord uitvoert, staan beide klokken tot 5
  seconden stil; daarna loopt de jouwe, of de zet nu staat of niet. Met een klok denkt
  Maia langer na over moeilijke zetten dan over duidelijke, net als mensen, en sneller als de tijd opraakt. Tussen twee spelers start de klok met de eerste zet van wit en
  staat hij stil in een eerdere stelling. Hij staat ook stil zolang de
  app niet op de voorgrond is (in de desktop-app: zolang het venster
  geminimaliseerd is). Wie door zijn tijd heen is, verliest, tenzij de
  andere kant geen materiaal meer heeft om mat te zetten: dan is het
  remise. „Zonder klok”, de standaardinstelling, speelt zoals voorheen.
- Om te zetten tik of klik je op een stuk en daarna op het doelveld; in
  de desktop-app kun je het stuk er ook heen slepen. Een
  pion die de laatste rij bereikt, vraagt in welk stuk hij promoveert; in de desktop-app kiest ook een
  toets: de letter van het stuk, zoals in de zetgeschiedenis of in het
  Engels, of Enter voor een dame.
- **Zet terugnemen** en **Zet opnieuw uitvoeren** lopen door de zetten;
  tegen een engine neemt Terugnemen jouw zet en het antwoord samen terug.
  **Bord draaien** draait het bord om.
- Tik of klik op een zet in de zetgeschiedenis om precies die stelling te
  zien; de zet is in de lijst gemarkeerd. Ben je daar aan zet, dan kun je
  vanaf daar verder spelen. Tegen Stockfish of Maia wordt een stelling
  waarin de tegenstander aan zet is alleen getoond: ga verder met Zet
  opnieuw uitvoeren of een andere zet uit de geschiedenis.
- Zolang er een eerdere stelling op het bord staat, meldt de statusregel
  dat; een zet die je daar doet, laat de zetten erna vervallen. In de
  desktop-app lopen de pijltoetsen naar links en rechts door de zetten,
  en Cmd+Z, Cmd+Shift+Z en Cmd+N (Ctrl op Windows en Linux) zijn
  Terugnemen, Opnieuw uitvoeren en Nieuwe partij.
- Staat de evaluatie aan, dan staat die naast elke regel van de
  zetgeschiedenis. Na een analyse heeft elke regel zijn evaluatie en
  dragen de opvallende zetten hun teken (?!, ?, ??).
- De zetgeschiedenis, het overzicht, de hints en de openingsnamen
  schrijven zetten met de stukletters K, D, T, L, P; PGN-bestanden houden
  de Engelse letters.

## Hulp tijdens de partij

- **Hint** markeert de beste zet op het bord. Onder de knoppen noemt hij
  andere zetten die ongeveer even goed zijn, als die er zijn. Staat de
  evaluatie aan, dan staat bij elke zet de evaluatie vanuit wit gezien,
  een mat als `#3`.
- Staat de evaluatie aan, dan wordt na elke zet van jou tegen een engine
  een zwakke zet aangeduid als onnauwkeurigheid, fout of blunder, met het
  verlies in pionnen.
- **Evaluatie tonen** toont het oordeel van de engine over de stelling,
  in pionnen, vanuit wit gezien: plus is goed voor wit. Standaard staat
  het uit.
- **Partij analyseren** in het menu (de drie puntjes) controleert een
  partij zet voor zet en somt de fouten op: die van jou tegen Stockfish
  of Maia, anders die van beide kanten. Volgde de partij een lijn van de
  Openingstraining – voortgezet vanuit een training of niet –, dan noemt
  het overzicht de lijn en haar laatste zet, beoordeelt die zetten niet
  en zegt waar je eerste fout na de lijn kwam, of dat er geen was: of je
  alleen de zetten kent of ook weet hoe het daarna verdergaat. Zolang
  die loopt, wachten het bord, Terugnemen, Opnieuw uitvoeren en de
  zetgeschiedenis; tik of klik op de voortgang onder de knoppen om haar
  te annuleren (in de desktop-app ook met Esc).
- **Fouten oefenen** in dat overzicht zet elk van je fouten en blunders
  als puzzel neer: de stelling vóór de laatste zet van de tegenstander,
  die zet, en dan zoek je een betere zet dan de jouwe; een fout bij de eerste
  zet van de partij begint in de beginstelling, met jou aan zet. Een van de drie
  beste zetten van de engine telt ook als die hoogstens een halve pion
  slechter is dan de beste, net als elke zet die mat zet. Tegen Stockfish
  of Maia oefen je alleen je eigen fouten; in een partij met z'n tweeën
  of een geïmporteerde die van beide kanten. **Hint** en **Oplossing
  tonen** werken zoals bij puzzels, en niets telt mee voor je
  puzzelrating. Na een foutloze oplossing volgt de volgende fout vanzelf;
  **Volgende fout** gaat op elk moment verder, en bij de laatste zet
  **Terug naar de partij** de partij terug zoals hij was. Nieuwe partij en
  PGN importeren beëindigen het oefenen. Ook het sluiten van de app
  beëindigt het; een partij die nog loopt blijft bewaard. Een elektronisch
  bord wordt hierbij niet gebruikt: je speelt op het scherm, het bord rust
  zolang.
- **Vermijdbaar** staat in het overzicht bij een fout waar de meeste
  spelers een goede zet vinden, **moeilijk te zien** bij een fout die
  maar weinigen hadden vermeden. Staat er niets bij, dan ligt die
  ertussenin of is er geen duidelijke schatting. Maia schat dat op basis
  van hoe mensen op Lichess spelen: in een partij tegen Maia voor
  spelers met haar rating, anders voor spelers met rating 1500 op
  Lichess. Het oefenen begint met de vermijdbare fouten; in elke groep
  komen die het laatst waarbij één kant al ver voor stond. Na een
  oplossing staat er meestal bij hoeveel spelers daar een goede zet
  vinden. Bij Chess960 ontbreekt dit alles.

## Openingen

- De **Openingstraining** in Nieuwe partij oefent een van 20 bekende
  openingen. De app speelt de andere kant en accepteert alleen het juiste
  antwoord; met ‘Zetsuggestie tonen’ markeert ze dat antwoord. Aan het
  eind kun je de lijn herhalen, een andere kiezen of vrij verdergaan.
- Elke opening heeft meerdere varianten. Is daar **Varianten spelen**
  aangevinkt, dan neemt elke start er één,
  een andere dan de vorige keer, en noemt hem zodra de keuze van de andere
  kant op het bord staat. Voor jou blijft er in elke stelling precies één
  juiste zet. De varianten hangen af van de kleur die je oefent: met wit
  kom je de keuzes van zwart tegen, met zwart die van wit.
- Is daar **Tegenstander mag van de lijn afwijken (Maia)** aangevinkt,
  dan speelt de andere kant als een menselijke tegenstander: zodra de
  opening op het bord staat, speelt Maia, met de rating die het laatst
  voor haar is gekozen, soms een andere gebruikelijke zet dan die van de
  lijn. Een melding zegt dat, en de partij gaat verder tegen Maia; Zet
  terugnemen werkt dan zoals in elke partij tegen Maia. Nieuwe partij biedt
  de lijn opnieuw aan. Hoe vaak dat gebeurt, hangt af van de opening en
  de rating.
- De app onthoudt hoe goed je een lijn kent. Een beurt telt als hij
  zonder zetsuggestie tot het eind wordt gespeeld: drie op rij zonder
  fout, en de lijn zit. Een verkeerde zet of een zet die de app met Zet opnieuw uitvoeren voor je speelt, laat de telling opnieuw beginnen; een zet terugnemen niet. Zonder elektronisch bord wordt een verkeerde
  zet op het scherm even getoond en teruggenomen. Het venster aan het
  eind zegt hoe de beurt heeft geteld, of waarom niet: een beurt die na een herstart is hervat terwijl je al had gezet, of die na het tellen opnieuw is gespeeld, telt niet. Met varianten komen lijnen die nog
  niet zitten vaker. Op een elektronisch bord verschijnt een stuk op een
  verkeerd veld als afwijking en is het geen fout.
- **Voortgang** in het menu toont je puzzelrating en per opening en
  kleur of de hoofdvariant zit – of, als je varianten speelt, hoeveel
  daarvan –, en de eindspelen die je zijn gelukt. Elk daarvan kun
  je daar terugzetten.
- De **Openingsbibliotheek** in het menu toont elke opening zet voor zet,
  zonder partij, met haar varianten om uit te kiezen. De zoekfunctie vindt ook de
  varianten, op hun naam in de taal van de app of in het Engels, en
  opent de opening bij de gevonden variant.

## Puzzels

- **Puzzels** in Nieuwe partij geeft tactische opgaven: stellingen uit
  echte partijen waarin één zet of een korte reeks materiaal wint of mat
  zet. De puzzel bepaalt welke kleur je speelt.
- Eerst zet de tegenstander; die zet is op het bord gemarkeerd. Zoek dan
  de beste zet voor jouw kant. Bestaat de oplossing uit meerdere zetten,
  dan antwoordt de app op elke juiste zet tot de puzzel is opgelost. Elke
  zet die mat zet lost hem op, ook als de opgeslagen oplossing op een
  andere manier mat zet.
- Een verkeerde zet wordt even getoond en teruggenomen; probeer het
  opnieuw.
- **Hint** markeert het stuk dat moet zetten. **Oplossing tonen** speelt
  de rest van de oplossing zet voor zet.
- Je **puzzelrating** begint bij 1200 en staat naast de rating van de
  puzzel. Los je een puzzel op zonder verkeerde zet, hint of oplossing,
  dan stijgt hij, anders daalt hij; moeilijkere puzzels tellen zwaarder.
  De eerste puzzels tellen het zwaarst, zo vindt de rating meestal na
  een paar puzzels je niveau. De volgende puzzel wordt dicht bij je
  rating gekozen; puzzels die je kort geleden speelde, komen niet snel
  terug. Ga je naar de volgende puzzel voordat je er een hebt opgelost, dan
  telt die als niet opgelost; de verandering van je rating blijft bij
  de volgende puzzel zichtbaar. Verlaat je een puzzel onopgelost voor
  een partij of de trainer, dan telt dat niet: hij wacht, zonder
  rating, en komt terug wanneer je weer puzzels start, ook na een
  herstart.
- Zijn de puzzels toch te makkelijk of te moeilijk, zet ze dan in Nieuwe
  partij op **Makkelijker** of **Moeilijker** dan je rating, met ongeveer
  300 punten; **Normaal** is de standaard. Je rating telt op dezelfde
  manier: een moeilijkere puzzel oplossen levert gewoon meer op.
- Na een foutloze oplossing volgt de volgende puzzel vanzelf. Anders
  blijft de stelling staan tot je op **Volgende puzzel** drukt.
- Zet terugnemen, de evaluatie en de hints van de engine staan uit bij
  puzzels. Elektronische borden worden nog niet voor puzzels gebruikt;
  los ze op het scherm op. De NEW GAME-knop van een Chessnut start de
  volgende puzzel; zolang een puzzel niet is opgelost, druk je er twee
  keer op.
- Als de app wordt gesloten, blijft een begonnen puzzel bewaard; na een
  afgeronde puzzel gaat de volgende start verder met een nieuwe puzzel.
  De ongeveer 20.000 puzzels komen uit de vrije puzzeldatabase van
  Lichess.

## Eindspelen

- **Eindspelen** in Nieuwe partij zet een stelling van een elementair
  eindspel op, die je tegen Stockfish op volle sterkte speelt. De
  stelling bepaalt je kleur; jij bent aan zet.
- Kies het eindspel in hetzelfde venster, in de lijst die bij de keuze
  Eindspelen verschijnt. Er zijn er tien: dame
  tegen koning, toren tegen koning, koning en pion (winnen, en er remise
  tegen houden), dame tegen een pion op zijn zevende rij (winnen, en met
  de pion remise houden), de Lucena- en de Philidor-stelling, twee lopers
  tegen koning, en loper en paard tegen koning.
- De statusregel zegt wat er te doen is: de koning matzetten, het
  eindspel winnen of remise houden. Een te winnen eindspel is gelukt als
  de tegenstander mat staat of alleen nog de koning heeft tegen jouw dame
  of toren en die niet kan slaan. Remise is gehouden als de partij remise
  wordt, of als je 30 zetten hebt gedaan en Stockfish met zijn antwoord
  op de laatste geen winst ziet; ziet het die wel, dan gaat het eindspel
  door. Remise waar gewonnen moest worden, matgezet worden of met alleen
  je koning overblijven tegen een dame of toren die je niet kunt slaan
  beëindigt het als niet gelukt.
- De matvoeringen beginnen elke keer met een nieuwe willekeurige
  stelling; de andere eindspelen met een bekende stelling, over het bord
  verschoven, gespiegeld of met verwisselde kleuren.
- **Opnieuw** zet dezelfde stelling nog eens op, zodra er een zet is
  gespeeld. **Nieuwe stelling** zet een andere stelling van hetzelfde eindspel
  op. Een ander eindspel kies je bij Nieuwe partij. Zet terugnemen werkt ook na afloop van het eindspel.
- Een eindspel dat één keer is gelukt, krijgt een vinkje in de lijst;
  **Voortgang** in het menu toont ze alle tien en kan de vinkjes
  terugzetten.
- De hint toont ook in een eindspel de zet van Stockfish. Een eindspel
  dat met een hint is gelukt, krijgt geen vinkje; **Opnieuw** of
  **Nieuwe stelling** begint weer zonder.
- De evaluatie en de partijanalyse staan uit in een eindspel. Als je een partij begint of de app sluit, blijft het
  eindspel bewaard en komt het terug zoals het was wanneer je weer
  Eindspelen kiest.

## Chess960

- Met **Chess960** bij Nieuwe partij begint elke partij vanuit een van de
  960 beginopstellingen, willekeurig gekozen: de stukken op de achterste
  rij staan door elkaar, voor beide kanten gelijk, en de pionnen staan
  zoals altijd. Dat kan tegen Stockfish, Maia of een tweede persoon; de
  app toont het nummer van de opstelling.
- Maia heeft alleen van gewone schaakpartijen geleerd. In Chess960
  speelt Maia daarom merkbaar zwakker dan de gekozen rating; een hogere
  rating speelt wel nog steeds sterker dan een lagere.
- Om te rokeren zet je de koning op zijn eigen toren. Koning en toren
  staan daarna zoals bij gewoon schaken: op g1 en f1 of op c1 en d1. Leidt
  geen gewone koningszet naar g1 of c1, dan kun je de koning ook direct
  daarheen zetten.
  Selecteer je de koning, dan krijgt ook de toren een groene
  stip: die staat voor rokeren, niet voor het slaan van je eigen stuk.
- Op een elektronisch bord zet je de stukken op zoals op het scherm;
  tot ze kloppen, lichten de afwijkende velden op. Rokeer zoals de
  FIDE-regels aanraden: koning optillen, toren verplaatsen, koning
  neerzetten. Wisselen koning en toren alleen van veld, dan merkt het
  Pegasus geen verschil; doe die rokade op het scherm.

## Partijen opslaan en laden

- **PGN exporteren** in het menu geeft de hele partij door in PGN, het
  formaat dat andere schaakprogramma's lezen, ook als er een eerdere
  stelling op het bord staat: op Android aan een app naar keuze, op de
  desktop als bestand. Op Android slaat **PGN als bestand opslaan** haar
  op een plek naar keuze op. Een geïmporteerde partij houdt haar spelers,
  evenement, datum en uitslag.
- **PGN importeren** opent een PGN-bestand; loopt er een partij, dan
  vraagt de app eerst, want de geïmporteerde partij vervangt haar. Staan
  er meerdere partijen in het bestand, kies er dan een. De partij wordt
  bij de laatste zet geladen; Zet terugnemen loopt erdoor terug, en je
  kunt op elk punt verder spelen. Een bestand waarvan de stelling niet te
  spelen is, bijvoorbeeld zonder koning of met meer stukken dan een partij kan
  opleveren, wordt met een melding geweigerd.
- Zetten in lange notatie (e2-e4) en bestanden met alleen zetten,
  zonder koppen, worden ook gelezen. Een partij waarvan een
  commentaar of variant nooit wordt gesloten, wordt tot dat punt
  gelezen, en een melding zegt dat.

## Elektronische borden

MoveAPiece werkt met het DGT Pegasus en de Chessnut Air, Air+, Pro en Go
via Bluetooth, en met de klassieke DGT e-Boards via USB of Bluetooth.

- Zet het bord aan en druk op de bordknop (naast Hint). Kies je bord uit
  de lijst; de app herkent het type zelf. Sta op Android
  Bluetooth-toegang toe als daarom gevraagd wordt; staat Bluetooth uit,
  dan vraagt de app om het aan te zetten.
- Zetten op het bord verschijnen op het scherm, en het antwoord van de
  tegenstander licht op het bord op: voer het daar uit. Op het scherm kun
  je tegelijk gewoon zetten.
- Als de stukken niet bij de partij passen, noemt een melding de velden
  en tonen de leds waar. De zet van de app wacht tot het bord klopt.
- **Pegasus**: het bord merkt alleen dat een veld bezet is, niet door
  welk stuk. Promoties kies je op het scherm. Is een slagzet onduidelijk,
  til dan het stuk op het doelveld kort op.
  Een stelling die op het bord is opgezet kan in de Android-app met een
  foto worden overgenomen: kies 'Stelling van het bord overnemen' in het
  menu of tik op de melding die verschijnt, en fotografeer het bord schuin
  van boven, met het hele bord in beeld. Vergelijk elk stuk van de gelezen
  stelling met het bord, tik op een veld om het te wijzigen en bevestig. De foto wordt op je
  toestel gelezen en niet bewaard.
- **Chessnut**: het bord herkent elk stuk. Een stelling die op het bord
  is opgezet kan worden overgenomen: tik of klik op de melding die
  verschijnt. De NEW GAME-knop op het bord start een nieuwe partij; tijdens
  een partij druk je er twee keer op.
- **DGT e-Board** (USB of Bluetooth): het bord herkent elk stuk; een
  stelling die erop is opgezet kan worden overgenomen zoals bij een
  Chessnut. Het heeft geen leds: het antwoord van de tegenstander en de
  velden die moeten worden rechtgezet staan op het scherm. Op Android toont een DGT3000 of DGT XL aan de kabel van het bord ook
  de tijden van de partij en het antwoord van de tegenstander, tot het
  op het bord staat: zet de DGT3000 op optie 25 en zet hem aan voordat
  je het bord verbindt of een nieuwe partij begint. De tijd van wit
  staat links; de klok van de app beslist: een zet op het bord schakelt hem om, de hendel en de knoppen van de klok doen niets. Sluit op
  Android een USB-bord aan (met een OTG-adapter) en sta MoveAPiece toe het
  te gebruiken; de bordknop maakt dan direct verbinding. Een
  Bluetooth-bord koppel je één keer in de Bluetooth-instellingen van
  Android; daarna staat het bovenaan de lijst. Een USB-bord met een
  Chessconnect Adapter (chessconnect.de/chessconnect-adapter) op zijn poort heeft geen kabel naar het apparaat
  of de computer nodig: in beide apps staat de adapter als "Chessconnect Adapter" bovenaan
  de lijst. Op de computer staan beide
  soorten bovenaan de lijst. Op Linux moet je gebruiker in de groep
  `dialout` zitten, en een Bluetooth-bord heeft een `rfcomm`-koppeling
  nodig.
- Druk nogmaals op de bordknop om de verbinding te verbreken.

## Goed om te weten

- MoveAPiece werkt volledig offline en verzamelt geen gegevens; het
  privacybeleid staat in het menu onder "Over MoveAPiece".
- Stopt Stockfish, dan wordt hij vanzelf opnieuw gestart; stopt hij nog
  eens, dan zegt de statusregel dat, en probeert je volgende zet, Zet
  terugnemen of Nieuwe partij het opnieuw.
- Als de app wordt gesloten, blijft een begonnen partij, training of
  puzzel bewaard; na een afgeronde begint de volgende start met wat je
  het laatst in Nieuwe partij hebt gekozen.
- De app is vrije software onder de GPL. Broncode, releases en de
  issuetracker voor vragen en foutmeldingen staan op
  github.com/egdels/moveapiece.
- De website is egdels.github.io/moveapiece (in het Engels). "Over
  MoveAPiece" in het menu leidt daarheen, naar de issuetracker, het
  privacybeleid en de licenties, en noemt de versie; in de Android-app van
  Google Play leidt het ook naar het beoordelen van de app.
