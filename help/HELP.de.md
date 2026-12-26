# MoveAPiece Hilfe

MoveAPiece startet direkt in eine Partie. Alles, was sich einstellen
lässt, steht im Dialog Neue Partie, und die App merkt es sich für das
nächste Mal.

## Spielen

- **Neue Partie** (der erste Knopf) wählt den Gegner: Stockfish, Maia,
  eine zweite Person am selben Bildschirm, das Eröffnungstraining,
  Puzzles oder Endspiele. Dort wählst du auch die Farbe, in der Android-App auch die
  Spielstärke.
- **Stockfish** spielt mit einer Elo-Stärke von 1320 bis 3190. **Maia**
  spielt wie ein menschlicher Spieler mit der gewählten Wertung, von 800
  bis 2400, Fehler inklusive. In der Desktop-App stellst du die Stärke
  mit dem Schieberegler neben dem Brett ein, auch während der Partie.
- Neue Partie bietet auch eine **Uhr** an, gegen Stockfish oder Maia und
  für zwei Spieler: 5, 10 oder 30 Minuten, oder 15 Minuten plus 10
  Sekunden pro Zug. Gegen ein Programm läuft deine Zeit ab deinem ersten
  Zug, wann immer du am Zug bist, auch in einer früheren Stellung; die
  Uhr des Programms läuft, während es nachdenkt. Solange du seinen Zug
  auf einem verbundenen Brett ausführst, stehen beide Uhren bis zu 5 Sekunden;
  dann läuft deine, ob der Zug steht oder nicht. Mit Uhr
  denkt Maia über schwierige Züge länger nach als über klare, wie Menschen auch, und schneller, wenn die Zeit knapp wird. Zwischen zwei Spielern startet die Uhr mit dem ersten
  Zug von Weiß und steht in einer früheren Stellung. Sie steht auch,
  solange die App nicht im Vordergrund ist (in der Desktop-App: solange
  ihr Fenster minimiert ist). Wem die Zeit ausgeht, der verliert, außer
  der Gegenseite fehlt das Material zum Mattsetzen: dann ist es remis.
  „Ohne Uhr“, die Voreinstellung, spielt wie bisher.
- Zum Ziehen tippst oder klickst du eine Figur an und dann ihr Zielfeld;
  in der Desktop-App kannst du die Figur auch dorthin ziehen.
  Erreicht ein Bauer die letzte Reihe, fragt die App, welche Figur er wird; in der Desktop-App wählt auch
  eine Taste: der Buchstabe der Figur, wie im Zugverlauf oder
  englisch, oder Enter für eine Dame.
- **Zug zurücknehmen** und **Zug wiederherstellen** gehen durch die Züge;
  gegen eine Engine nimmt Zurücknehmen deinen Zug und die Antwort
  zusammen zurück. **Brett drehen** dreht das Brett um.
- Tippst oder klickst du einen Zug im Zugverlauf an, zeigt das genau diese
  Stellung; der Zug ist in der Liste markiert. Bist du dort am Zug,
  kannst du von dort weiterspielen. Gegen Stockfish oder Maia wird eine
  Stellung mit dem Gegner am Zug nur angezeigt: weiter geht es mit Zug
  wiederherstellen oder einem anderen Zug im Verlauf.
- Solange eine frühere Stellung auf dem Brett steht, sagt die Statuszeile
  das; ein Zug, den du dort machst, verwirft die Züge danach. In der
  Desktop-App gehen die Pfeiltasten links und rechts durch die Züge, und
  Cmd+Z, Cmd+Umschalt+Z und Cmd+N (unter Windows und Linux Strg) sind
  Zurücknehmen, Wiederherstellen und Neue Partie.
- Ist die Bewertung eingeschaltet, steht sie neben jeder Zeile des
  Zugverlaufs. Nach einer Analyse hat jede Zeile ihre Bewertung, und die
  auffälligen Züge tragen ihr Zeichen (?!, ?, ??).
- Zugverlauf, Bericht, Tipps und Eröffnungsnamen schreiben die Züge mit
  den Figurenbuchstaben K, D, T, L, S; PGN-Dateien behalten die
  englischen Buchstaben.

## Hilfe während der Partie

- **Tipp** markiert den besten Zug auf dem Brett. Unter den Knöpfen
  nennt er andere Züge, die etwa gleich gut sind, falls es welche gibt.
  Ist die Bewertung eingeschaltet, steht bei jedem seine Bewertung aus
  Sicht von Weiß, ein Matt als `#3`.
- Ist die Bewertung eingeschaltet, wird nach jedem deiner Züge gegen eine
  Engine ein schwacher Zug als Ungenauigkeit, Fehler oder Patzer benannt,
  mit dem Verlust in Bauern.
- **Bewertung anzeigen** zeigt die Einschätzung der Stellung durch die
  Engine in Bauern, aus Sicht von Weiß: Plus ist gut für Weiß.
  Standardmäßig ist sie aus.
- **Partie analysieren** im Menü (die drei Punkte) prüft eine Partie Zug
  für Zug und listet die Fehler auf: deine in einer Partie gegen
  Stockfish oder Maia, sonst die beider Seiten. Ist die Partie einer
  Linie des Eröffnungstrainings gefolgt – aus einem Training fortgesetzt
  oder nicht –, nennt der Bericht die Linie und ihren letzten Zug, lässt
  diese Züge unbewertet und sagt, wo dein erster Fehler nach der Linie
  kam oder dass es keinen gab: ob du nur die Züge kennst oder auch
  weißt, wie es danach weitergeht. Solange sie läuft, warten das Brett,
  Zurücknehmen, Wiederherstellen und der Zugverlauf; ein Tippen oder
  Klicken auf ihren Fortschritt unter den Knöpfen bricht sie ab (in der
  Desktop-App auch Esc).
- **Fehler üben** in diesem Bericht stellt jeden deiner Fehler und Patzer
  als Puzzle: die Stellung vor dem letzten Zug des Gegners, dieser Zug,
  dann findest du einen besseren als deinen; ein Fehler im ersten Zug
  der Partie beginnt in der Ausgangsstellung, mit dir am Zug. Einer der drei besten Züge
  der Engine zählt auch, wenn er höchstens einen halben Bauern schlechter
  ist als der beste, ebenso jeder Zug, der mattsetzt. Gegen Stockfish oder
  Maia werden nur deine eigenen Fehler geübt, in einer Partie zu zweit
  oder einer importierten die beider Seiten. **Tipp** und **Lösung
  zeigen** funktionieren wie bei den Puzzles; für die Puzzle-Wertung
  zählt nichts davon. Nach einer sauberen Lösung folgt der nächste Fehler
  von selbst; **Nächster Fehler** geht jederzeit weiter, und beim letzten
  stellt **Zurück zur Partie** die Partie wieder her, wie sie war. Neue
  Partie und PGN importieren beenden das Üben. Auch das Schließen der App
  beendet es; eine noch laufende Partie bleibt erhalten. Ein elektronisches
  Brett wird dabei nicht genutzt: Du spielst auf dem Bildschirm, das Brett
  ruht so lange.
- **Vermeidbar** steht im Bericht bei einem Fehler, wenn die meisten
  Spieler dort einen guten Zug finden, **schwer zu sehen**, wenn ihn nur
  wenige vermieden hätten. Steht nichts dabei, liegt er dazwischen, oder
  es gibt keine klare Schätzung. Maia schätzt das danach, wie Menschen
  auf Lichess spielen: in einer Partie gegen Maia für Spieler mit deren
  Wertung, sonst für Spieler mit Wertung 1500 auf Lichess. Das Üben beginnt mit
  den vermeidbaren Fehlern; in jeder Gruppe kommen die zuletzt, bei
  denen eine Seite schon weit vorn lag. Nach einer Lösung steht meist
  dabei, wie viele Spieler dort einen guten Zug finden. Bei Chess960
  entfällt das alles.

## Eröffnungen

- Das **Eröffnungstraining** unter Neue Partie übt eine von 20 bekannten
  Eröffnungen. Die App spielt die andere Seite und nimmt nur die richtige
  Antwort an; mit „Zugvorschlag anzeigen“ markiert sie diese Antwort. Am
  Ende kannst du die Linie wiederholen, eine andere wählen oder frei
  weiterspielen.
- Jede Eröffnung hat mehrere Varianten. Ist dort **Varianten spielen**
  angehakt, nimmt jeder Start eine davon, eine
  andere als zuletzt, und nennt sie, sobald die Wahl der anderen
  Seite auf dem Brett steht. Für dich gibt es weiterhin in jeder Stellung
  genau einen richtigen Zug. Die Varianten hängen von der Farbe ab, die
  du übst: Mit Weiß triffst du auf die Möglichkeiten von Schwarz, mit
  Schwarz auf die von Weiß.
- Ist dort **Gegner darf die Linie verlassen (Maia)** angehakt, spielt
  die andere Seite wie ein menschlicher Gegner: Sobald die Eröffnung auf
  dem Brett steht, spielt Maia mit der zuletzt für sie gewählten Wertung
  manchmal einen anderen üblichen Zug als den der Linie. Ein Hinweis
  sagt das, und die Partie geht gegen Maia weiter; Zug zurücknehmen
  wirkt dann wie in jeder Partie gegen Maia. Neue Partie bietet die
  Linie wieder an. Wie oft die Linie verlassen wird, hängt von der
  Eröffnung und der Wertung ab.
- Die App merkt sich, wie gut du eine Linie kannst. Ein Durchlauf zählt,
  wenn er ohne Zugvorschlag bis zum Ende gespielt wird: drei davon in
  Folge ohne Fehler, und die Linie sitzt. Ein falscher Zug oder einer, den „Zug wiederherstellen“ für dich spielt, lässt die Zählung neu beginnen; ein zurückgenommener Zug nicht. Ohne elektronisches Brett wird ein
  falscher Zug auf dem Bildschirm kurz gezeigt und zurückgenommen. Der Dialog am Ende sagt, wie der Durchlauf gezählt hat, oder warum nicht:
  Ein nach einem Neustart fortgesetzter Durchlauf, in dem du schon gezogen hattest, oder ein nach dem Zählen noch einmal gespielter zählt nicht.
  Mit Varianten kommen Linien, die noch nicht sitzen, öfter. Auf einem
  elektronischen Brett erscheint eine falsch gestellte Figur als
  Abweichung und ist kein Fehler.
- **Fortschritt** im Menü zeigt deine Puzzle-Wertung und für jede
  Eröffnung und Farbe, ob die Hauptvariante sitzt – oder, wenn du
  Varianten spielst, wie viele davon –, dazu die geschafften Endspiele.
  Alle drei lassen sich dort einzeln zurücksetzen.
- Die **Eröffnungsbibliothek** im Menü zeigt jede Eröffnung Zug für Zug,
  ohne Partie, mit ihren Varianten zur Auswahl. Ihre Suche findet auch die
  Varianten, nach ihren Namen in der Sprache der App oder auf
  Englisch, und öffnet die Eröffnung bei der gefundenen Variante.

## Puzzles

- **Puzzles** unter Neue Partie stellt Taktikaufgaben: Stellungen aus
  echten Partien, in denen ein Zug oder eine kurze Zugfolge Material
  gewinnt oder mattsetzt. Welche Farbe du spielst, bestimmt das Puzzle.
- Zuerst zieht der Gegner; sein Zug ist auf dem Brett markiert. Dann
  findest du den besten Zug für deine Seite. Hat die Lösung mehrere
  Züge, antwortet die App auf jeden richtigen, bis das Puzzle gelöst ist.
  Jeder Zug, der mattsetzt, löst es, auch wenn die gespeicherte Lösung
  anders mattsetzt.
- Ein falscher Zug wird kurz gezeigt und zurückgenommen; versuch es noch
  einmal.
- **Tipp** markiert die Figur, die ziehen muss. **Lösung zeigen** spielt
  den Rest der Lösung Zug für Zug vor.
- Deine **Puzzle-Wertung** beginnt bei 1200 und steht neben der Wertung
  des Puzzles. Löst du ein Puzzle ohne falschen Zug, Tipp oder Lösung,
  steigt sie, sonst sinkt sie; schwerere Puzzles zählen mehr. Die ersten
  Puzzles zählen am stärksten, so findet die Wertung dein Niveau meist
  nach wenigen Puzzles. Das nächste Puzzle wird nahe deiner Wertung
  ausgesucht; kürzlich gespielte Puzzles kommen nicht so bald wieder.
  Gehst du zum nächsten Puzzle, bevor eines gelöst ist, zählt es als
  nicht gelöst; die Änderung deiner Wertung bleibt beim nächsten
  Puzzle zu sehen. Verlässt du ein Puzzle ungelöst für eine Partie
  oder das Training, zählt das nicht: Es wartet ohne Wertung und kommt
  wieder, wenn du Puzzles startest, auch nach einem Neustart.
- Sind dir die Puzzles trotzdem zu leicht oder zu schwer, stelle sie
  unter Neue Partie **Leichter** oder **Schwerer** als deine Wertung, um
  etwa 300 Punkte; **Normal** ist voreingestellt. Deine Wertung zählt
  dabei genauso: Ein schwereres Puzzle bringt beim Lösen einfach mehr.
- Nach einer sauberen Lösung folgt das nächste Puzzle von selbst. Sonst
  bleibt die Stellung stehen, bis du **Nächstes Puzzle** drückst.
- Zug zurücknehmen, die Bewertung und die Tipps der Engine sind bei
  Puzzles aus. Elektronische Bretter werden für Puzzles noch nicht
  genutzt; löse sie auf dem Bildschirm. Der NEW-GAME-Knopf eines
  Chessnut startet das nächste Puzzle; solange ein Puzzle ungelöst ist,
  drückst du ihn zweimal.
- Wird die App geschlossen, bleibt ein angefangenes Puzzle erhalten;
  nach einem beendeten geht es beim nächsten Start mit einem neuen
  Puzzle weiter. Die rund 20.000 Puzzles stammen aus der freien
  Puzzle-Datenbank von Lichess.

## Endspiele

- **Endspiele** unter Neue Partie bringt eine Stellung eines elementaren
  Endspiels aufs Brett, die du gegen Stockfish in voller Stärke spielst.
  Die Stellung bestimmt deine Farbe; du bist am Zug.
- Das Endspiel wählst du im selben Dialog, in der Liste, die bei der Wahl
  Endspiele erscheint. Es gibt zehn:
  Dame gegen König, Turm gegen König, König und Bauer (gewinnen und
  dagegen remis halten), Dame gegen einen Bauern auf seiner siebten Reihe
  (gewinnen und mit dem Bauern remis halten), die Lucena- und die
  Philidor-Stellung, zwei Läufer gegen König sowie Läufer und Springer
  gegen König.
- Die Statuszeile sagt, was zu tun ist: den König matt setzen, das
  Endspiel gewinnen oder remis halten. Ein Gewinn-Endspiel ist geschafft,
  wenn der Gegner matt ist oder nur noch den König gegen deine Dame oder
  deinen Turm hat und sie nicht schlagen kann. Ein Remis ist gehalten,
  wenn die Partie remis endet oder wenn du 30 Züge gemacht hast und
  Stockfish mit seiner Antwort auf den letzten keinen Gewinn sieht; sieht
  es einen, geht das Endspiel weiter. Ein Remis, wo zu gewinnen war, ein
  Matt gegen dich oder dein blanker König gegen eine Dame oder einen
  Turm, die du nicht schlagen kannst, beendet es als nicht geschafft.
- Die Mattführungen beginnen jedes Mal mit einer neuen Zufallsstellung;
  die anderen Endspiele mit einer bekannten Stellung, auf dem Brett
  verschoben, gespiegelt oder mit vertauschten Farben.
- **Nochmal** bringt dieselbe Stellung noch einmal aufs Brett, sobald ein
  Zug gespielt ist. **Neue Stellung** bringt eine andere Stellung desselben
  Endspiels. Ein anderes Endspiel wählst du unter Neue Partie.
  Zurücknehmen geht auch nach dem Ende des Endspiels.
- Ein einmal geschafftes Endspiel bekommt in der Liste einen Haken;
  **Fortschritt** im Menü zeigt alle zehn und kann die Haken
  zurücksetzen.
- Der Tipp zeigt auch im Endspiel den Zug von Stockfish. Ein mit Tipp
  geschafftes Endspiel bekommt keinen Haken; **Nochmal** oder **Neue
  Stellung** beginnt wieder ohne.
- Die Bewertung und die Partieanalyse sind im Endspiel aus. Wenn du eine Partie beginnst oder die App schließt,
  bleibt das Endspiel erhalten und kommt so zurück, wie es war, wenn du
  wieder Endspiele wählst.

## Chess960

- Mit **Chess960** unter Neue Partie beginnt jede Partie aus einer
  zufälligen der 960 Startstellungen: Die Figuren der Grundreihe stehen
  gemischt, für beide Seiten gleich, die Bauern wie gewohnt. Das geht
  gegen Stockfish, Maia oder eine zweite Person; die App zeigt die
  Nummer der Stellung an.
- Maia hat nur aus Partien im normalen Schach gelernt. In Chess960
  spielt Maia deshalb spürbar schwächer als die gewählte Wertung; eine
  höhere Wertung spielt aber weiterhin stärker als eine niedrigere.
- Zum Rochieren ziehst du den König auf seinen eigenen Turm. Danach
  stehen König und Turm wie im normalen Schach: auf g1 und f1 oder auf c1
  und d1. Führt kein gewöhnlicher Königszug auf g1 oder c1, kannst du den
  König auch direkt dorthin ziehen.
  Wählst du den König aus, trägt auch der Turm einen grünen
  Punkt: Er steht für die Rochade, nicht für das Schlagen der eigenen
  Figur.
- Am elektronischen Brett stellst du die Figuren nach dem Bildschirm auf;
  bis sie stimmen, leuchten die abweichenden Felder. Rochiere so, wie es
  die FIDE-Regeln empfehlen: König abheben, Turm ziehen, König absetzen.
  Tauschen König und Turm dabei nur ihre Felder, bemerkt das Pegasus
  keinen Unterschied; diese Rochade führst du auf dem Bildschirm aus.

## Partien speichern und laden

- **PGN exportieren** im Menü gibt die ganze Partie im PGN-Format
  weiter, das andere Schachprogramme lesen, auch wenn gerade eine frühere
  Stellung auf dem Brett steht: unter Android an eine App deiner Wahl, auf
  dem Desktop als Datei. Unter Android speichert **PGN als Datei
  speichern** sie an einem Ort deiner Wahl. Eine importierte Partie
  behält ihre Spieler, Veranstaltung, Datum und Ergebnis.
- **PGN importieren** öffnet eine PGN-Datei; läuft eine Partie, fragt die
  App vorher, denn die importierte Partie ersetzt sie. Enthält die Datei
  mehrere Partien, wählst du eine aus. Die Partie wird mit ihrem letzten
  Zug geladen; Zug zurücknehmen geht durch sie zurück, und du kannst an
  jeder Stelle weiterspielen. Eine Datei, deren Stellung sich nicht
  spielen lässt, etwa ohne König oder mit mehr Figuren, als eine Partie hervorbringen
  kann, wird mit einem Hinweis abgelehnt.
- Züge in langer Notation (e2-e4) und Dateien nur mit Zügen, ohne
  Kopfzeilen, werden auch gelesen. Eine Partie, deren Kommentar oder
  Variante nie geschlossen wird, wird bis dorthin gelesen, und ein
  Hinweis sagt das.

## Elektronische Bretter

MoveAPiece funktioniert mit dem DGT Pegasus und dem Chessnut Air, Air+,
Pro und Go über Bluetooth sowie mit den klassischen DGT e-Boards über USB
oder Bluetooth.

- Schalte das Brett ein und drücke den Brett-Knopf (neben Tipp). Wähle
  dein Brett aus der Liste; den Typ erkennt die App selbst. Unter Android
  erlaube den Bluetooth-Zugriff, wenn danach gefragt wird; ist Bluetooth
  aus, fragt die App, ob sie es einschalten soll.
- Züge auf dem Brett erscheinen auf dem Bildschirm, und die Antwort des
  Gegners leuchtet auf dem Brett auf: Führe sie dort aus. Auf dem
  Bildschirm kannst du gleichzeitig weiter ziehen.
- Passen die Figuren nicht zur Partie, nennt ein Hinweis die Felder, und
  die LEDs zeigen sie an. Der Zug der App wartet, bis das Brett stimmt.
- **Pegasus**: Das Brett erkennt nur, dass ein Feld besetzt ist, nicht
  mit welcher Figur. Umwandlungen wählst du auf dem Bildschirm. Ist ein
  Schlagzug unklar, hebe die Figur auf dem Zielfeld kurz an.
  Eine auf dem Brett aufgebaute Stellung lässt sich in der Android-App
  per Foto übernehmen: Wähle im Menü „Stellung vom Brett übernehmen“ oder
  tippe auf den Hinweis, der erscheint, und fotografiere das Brett schräg
  von oben, sodass es ganz im Bild ist. Vergleiche jede Figur der gelesenen
  Stellung mit dem Brett, tippe ein Feld an, um es zu ändern, und
  bestätige. Das Foto wird auf deinem
  Gerät gelesen und nicht gespeichert.
- **Chessnut**: Das Brett erkennt jede Figur. Eine auf dem Brett
  aufgebaute Stellung lässt sich übernehmen: Tippe oder klicke auf den
  Hinweis, der dann erscheint. Der NEW-GAME-Knopf am Brett startet eine
  neue Partie; während einer Partie drückst du ihn zweimal.
- **DGT e-Board** (USB oder Bluetooth): Das Brett erkennt jede Figur; eine
  darauf aufgebaute Stellung lässt sich wie beim Chessnut übernehmen. Es
  hat keine LEDs: Die Antwort des Gegners und die zu korrigierenden Felder
  zeigt der Bildschirm.
  Unter Android zeigt eine DGT3000 oder DGT XL am Kabel des Bretts
  außerdem die Zeiten der Partie und die Antwort des Gegners, bis sie
  auf dem Brett steht: Stelle die DGT3000 auf Option 25 und schalte sie
  ein, bevor du das Brett verbindest oder eine neue Partie startest. Die
  Zeit von Weiß steht links; es entscheidet die Uhr der App: Ein Zug auf dem Brett schaltet sie um, Hebel und Knöpfe der Uhr bewirken nichts.
  Unter Android steckst du ein USB-Brett an (mit
  OTG-Adapter) und erlaubst MoveAPiece den Zugriff; der Brett-Knopf
  verbindet dann direkt. Ein Bluetooth-Brett koppelst du einmal in den
  Bluetooth-Einstellungen von Android; danach steht es oben in der Liste.
  Ein USB-Brett mit einem Chessconnect Adapter (chessconnect.de/chessconnect-adapter) an seinem Anschluss braucht
  kein Kabel zum Gerät oder Computer: In beiden Apps steht der Adapter als „Chessconnect
  Adapter“ oben in der Liste.
  Am Computer stehen beide Arten oben in der Liste. Unter Linux muss dein
  Benutzer in der Gruppe `dialout` sein, und ein Bluetooth-Brett braucht
  eine `rfcomm`-Bindung.
- Ein erneuter Druck auf den Brett-Knopf trennt die Verbindung.

## Gut zu wissen

- MoveAPiece arbeitet komplett offline und sammelt keine Daten; die
  Datenschutzerklärung steht im Menü unter „Über MoveAPiece“.
- Hält Stockfish an, wird es von selbst neu gestartet; hält es noch
  einmal an, sagt die Statuszeile das, und dein nächster Zug, Zug
  zurücknehmen oder Neue Partie versuchen es erneut.
- Wird die App geschlossen, bleibt eine angefangene Partie, ein
  angefangener Durchlauf oder ein angefangenes Puzzle erhalten; nach
  einem beendeten beginnt der nächste Start mit dem, was du zuletzt in
  Neue Partie gewählt hast.
- Die App ist freie Software unter der GPL. Quellcode, Releases und der
  Issue-Tracker für Fragen und Fehlermeldungen sind unter
  github.com/egdels/moveapiece.
- Die Website ist egdels.github.io/moveapiece. „Über MoveAPiece“ im Menü
  führt dorthin, zum Issue-Tracker, zur Datenschutzerklärung und zu den
  Lizenzen und nennt die Version; in der Android-App von Google Play führt
  es auch zur Bewertung der App.
