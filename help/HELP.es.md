# Ayuda de MoveAPiece

MoveAPiece empieza directamente con una partida. Todo lo que se puede
elegir está en el diálogo Partida nueva, y la aplicación lo recuerda para
la próxima vez.

## Jugar

- **Partida nueva** (el primer botón) elige el rival: Stockfish, Maia,
  una segunda persona en la misma pantalla, el Entrenamiento de
  aperturas, los Ejercicios o los Finales. Ahí eliges también el color, y en la
  aplicación de Android también la fuerza.
- **Stockfish** juega con una fuerza Elo de 1320 a 3190. **Maia** juega
  como un jugador humano de la puntuación elegida, de 800 a 2400, errores
  incluidos. En la aplicación de escritorio la fuerza se ajusta con el
  control deslizante junto al tablero, también durante la partida.
- Partida nueva también ofrece un **reloj**, contra Stockfish o Maia y
  para dos jugadores: 5, 10 o 30 minutos, o 15 minutos más 10 segundos
  por jugada. Contra un programa, tu tiempo corre desde tu primera
  jugada siempre que te toca, también en una posición anterior; el reloj
  del programa corre mientras piensa. Mientras haces su jugada en un
  tablero conectado, ambos relojes se paran hasta 5
  segundos; luego corre el tuyo, esté hecha o no. Con reloj, Maia piensa
  más las jugadas difíciles que las claras, como hacen las personas, y más rápido cuando le queda poco tiempo.
  Entre dos jugadores el reloj empieza con la primera jugada de las
  blancas y se detiene en una posición anterior. También se detiene
  mientras la app no está en primer plano (en la aplicación de
  escritorio: mientras su ventana está minimizada). Quien se queda sin
  tiempo pierde, salvo que el otro bando no tenga material para dar
  mate: entonces son tablas. «Sin reloj», el valor predeterminado, juega
  como hasta ahora.
- Para mover, toca o haz clic en una pieza y luego en su casilla de
  destino; en la aplicación de escritorio también puedes arrastrarla. Un peón que llega a la última fila pregunta en qué pieza se convierte; en la aplicación de escritorio
  también elige una tecla: la letra de la pieza, como en el historial
  o en inglés, o Intro para una dama.
- **Deshacer jugada** y **Rehacer jugada** recorren las jugadas; contra
  un motor, Deshacer retira tu jugada y su respuesta a la vez. **Girar
  tablero** da la vuelta al tablero.
- Toca o haz clic en una jugada del historial para ver exactamente esa
  posición; la jugada queda marcada en la lista. Si allí te toca a ti,
  puedes seguir jugando desde ella. Contra Stockfish o Maia, una
  posición en la que le toca al rival solo se muestra: continúa con
  Rehacer jugada o con otra jugada del historial.
- Mientras hay una posición anterior en el tablero, la línea de estado lo
  indica; una jugada que hagas allí descarta las jugadas siguientes. En
  la aplicación de escritorio, las teclas de flecha izquierda y derecha
  recorren las jugadas, y Cmd+Z, Cmd+Mayús+Z y Cmd+N (Ctrl en Windows y
  Linux) son Deshacer, Rehacer y Partida nueva.
- Con la evaluación activada, esta aparece junto a cada fila del
  historial. Tras un análisis cada fila tiene su evaluación, y las jugadas
  señaladas llevan su marca (?!, ?, ??).
- El historial, el informe, las pistas y los nombres de las aperturas
  escriben las jugadas con las letras de pieza R, D, T, A, C; los
  archivos PGN conservan las letras inglesas.

## Ayuda durante la partida

- **Pista** marca la mejor jugada en el tablero. Debajo de los botones
  muestra otras jugadas casi igual de buenas, si las hay. Con la
  evaluación activada, cada una lleva su evaluación desde el punto de
  vista de las blancas, un mate como `#3`.
- Con la evaluación activada, después de cada una de tus jugadas contra
  un motor, una jugada débil se señala como imprecisión, error o error
  garrafal, con la pérdida en peones.
- **Mostrar evaluación** muestra la valoración de la posición por el
  motor, en peones, desde el punto de vista de las blancas: un más es
  bueno para las blancas. Está desactivada por defecto.
- **Analizar partida** en el menú (los tres puntos) revisa una partida
  jugada a jugada y enumera los errores: los tuyos contra Stockfish o
  Maia, y si no, los de ambos bandos. Si la partida siguió una línea del
  Entrenamiento de aperturas – continuada desde un entrenamiento o no –,
  el informe nombra la línea y su última jugada, no valora esas jugadas
  y dice dónde llegó tu primer error después de la línea, o que no hubo
  ninguno: si solo conoces las jugadas o también sabes cómo seguir.
  Mientras se ejecuta, el tablero, Deshacer, Rehacer y el historial
  esperan; toca o haz clic en su progreso debajo de los botones para
  cancelarlo (en la aplicación de escritorio, también Esc).
- **Practicar errores** en ese informe plantea cada uno de tus errores y
  errores garrafales como un ejercicio: la posición antes de la última
  jugada del rival, esa jugada, y luego encuentras una jugada mejor que la tuya; un error en la primera
  jugada de la partida empieza desde la posición inicial, con tu
  turno. Una de las tres mejores jugadas del motor también cuenta si
  está a menos de medio peón de la mejor, igual que cualquier jugada que
  dé mate. Contra Stockfish o Maia solo se practican tus propios errores;
  en una partida entre dos o una importada, los de ambos bandos.
  **Pista** y **Ver solución** funcionan como en los ejercicios, y nada
  cuenta para la puntuación de ejercicios. Tras una solución limpia, el
  siguiente error llega solo; **Siguiente error** avanza en cualquier
  momento, y en el último, **Volver a la partida** deja la partida como
  estaba. Partida nueva e Importar PGN terminan la práctica. Cerrar la
  aplicación también la termina; una partida aún en curso se conserva. Un
  tablero electrónico no se usa aquí: se juega en la pantalla y, mientras
  tanto, el tablero descansa.
- En el informe, **evitable** señala un error donde la mayoría de los
  jugadores encuentra una buena jugada, y **difícil de ver**, uno que
  pocos habrían evitado. Sin indicación, está entre ambos o no hay una
  estimación clara. Maia lo estima según cómo se juega en Lichess: en
  una partida contra Maia, para jugadores con la puntuación de Maia; si
  no, para jugadores con 1500 de puntuación en Lichess. La práctica empieza por los
  errores evitables; en cada grupo, los cometidos cuando un bando ya
  llevaba mucha ventaja van al final. Tras una solución suele decir
  cuántos jugadores encuentran allí una buena jugada. En Chess960 nada
  de esto aparece.

## Aperturas

- El **Entrenamiento de aperturas** en Partida nueva practica una de 20
  aperturas conocidas. La aplicación juega el otro bando y solo acepta la
  respuesta correcta; con «Mostrar sugerencia de jugada» marca esa
  respuesta. Al final puedes repetir la línea, elegir otra o continuar
  libremente.
- Cada apertura tiene varias variantes. Con **Jugar las variantes**
  marcado allí, cada inicio toma una,
  distinta de la anterior, y la nombra en cuanto la elección del otro bando está
  en el tablero. Para ti sigue habiendo una sola jugada correcta en cada
  posición. Las variantes dependen del color que entrenas: con blancas
  te encuentras con las opciones de las negras, con negras con las de las
  blancas.
- Con **El rival puede salirse de la línea (Maia)** marcado allí, el
  otro bando juega como un rival humano: una vez que la apertura está en
  el tablero, Maia, con la puntuación elegida para ella la última vez, juega
  a veces otra jugada habitual en lugar de la de la línea. Un aviso lo
  indica y la partida sigue contra Maia; Deshacer jugada funciona
  entonces como en cualquier partida contra Maia. Partida nueva vuelve a
  ofrecer la línea. La frecuencia depende de la apertura y de la puntuación.
- La aplicación recuerda lo bien que conoces una línea. Una pasada
  cuenta si se juega hasta el final sin sugerencia de jugada: tres
  seguidas sin errores, y la línea está dominada. Una jugada incorrecta o una hecha por ti con Rehacer jugada hace que la cuenta empiece de nuevo; deshacer una jugada con Deshacer jugada, no. Sin tablero electrónico, una
  jugada incorrecta en la pantalla se muestra un momento y se deshace. El
  diálogo final dice cómo ha contado la pasada, o por qué no: una pasada retomada tras un reinicio cuando ya habías jugado, o jugada de nuevo después de contar, no cuenta. Con variantes, las líneas
  que aún no están dominadas salen más a menudo. En un tablero
  electrónico una pieza mal colocada aparece como diferencia y no es un
  error.
- **Progreso** en el menú muestra tu puntuación de ejercicios y, para
  cada apertura y color, si su línea principal está dominada o, si
  juegas las variantes, cuántas de ellas lo están, además de los finales
  logrados. Cada uno se puede restablecer allí.
- La **Biblioteca de aperturas** en el menú muestra cada apertura jugada
  a jugada, sin partida, con sus variantes para elegir. Su búsqueda encuentra también las
  variantes, por sus nombres en el idioma de la aplicación o en
  inglés, y abre la apertura en la variante encontrada.

## Ejercicios

- **Ejercicios** en Partida nueva plantea ejercicios tácticos:
  posiciones de partidas reales en las que una jugada o una secuencia
  corta gana material o da mate. El ejercicio decide qué color juegas.
- Primero juega el rival; su jugada queda marcada en el tablero. Después
  encuentra la mejor jugada para tu bando. Si la solución tiene varias
  jugadas, la aplicación responde a cada jugada correcta hasta resolver
  el ejercicio. Cualquier jugada que dé mate lo resuelve, aunque la
  solución guardada dé mate de otra manera.
- Una jugada incorrecta se muestra un momento y se deshace; inténtalo de
  nuevo.
- **Pista** marca la pieza que tiene que moverse. **Ver solución** juega
  el resto de la solución jugada a jugada.
- Tu **puntuación de ejercicios** empieza en 1200 y aparece junto a la
  puntuación del ejercicio. Resolver un ejercicio sin jugada incorrecta,
  pista ni solución la sube; si no, baja, y los ejercicios más difíciles
  cuentan más. Los primeros ejercicios son los que más cuentan, así que
  la puntuación suele encontrar tu nivel en pocos ejercicios. El
  siguiente ejercicio se elige cerca de tu puntuación; los ejercicios
  jugados hace poco no vuelven pronto. Pasar al siguiente ejercicio sin haber resuelto uno cuenta como no
  resuelto; el cambio de tu puntuación sigue a la vista en el
  siguiente ejercicio. Dejar un ejercicio sin resolver por una partida
  o el entrenador no cuenta: el ejercicio espera, sin puntuar, y vuelve
  cuando empiezas de nuevo los ejercicios, también tras reiniciar.
- Si los ejercicios siguen siendo demasiado fáciles o difíciles,
  ponlos **Más fácil** o **Más difícil** que tu puntuación en Partida
  nueva, en unos 300 puntos; **Normal** es lo predeterminado. Tu
  puntuación cuenta igual: un ejercicio más difícil resuelto simplemente
  da más.
- Tras una solución limpia, el siguiente ejercicio llega solo. Si no, la
  posición se queda en el tablero hasta que pulses **Siguiente
  ejercicio**.
- Deshacer jugada, la evaluación y las pistas del motor están
  desactivadas en los ejercicios. Los tableros electrónicos todavía no se
  usan para los ejercicios; resuélvelos en la pantalla. El botón NEW
  GAME de un Chessnut inicia el siguiente ejercicio; mientras un
  ejercicio no esté resuelto, púlsalo dos veces.
- Al cerrar la aplicación, un ejercicio empezado se conserva; tras uno
  terminado, el próximo inicio sigue con un ejercicio nuevo. Los cerca
  de 20.000 ejercicios proceden de la base de datos libre de ejercicios
  de Lichess.

## Finales

- **Finales** en Partida nueva plantea una posición de un final básico,
  que juegas contra Stockfish a plena fuerza. La posición decide tu
  color; te toca mover.
- Elige el final en el mismo diálogo, en la lista que aparece al elegir
  Finales. Hay diez: dama contra
  rey, torre contra rey, rey y peón (ganar, y hacer tablas contra
  ellos), dama contra un peón en séptima (ganar, y hacer tablas con el
  peón), la posición de Lucena y la de Philidor, dos alfiles contra rey,
  y alfil y caballo contra rey.
- La línea de estado dice qué hay que hacer: dar mate al rey, ganar el
  final o hacer tablas. Un final que hay que ganar está logrado cuando el
  rival recibe mate o solo le queda el rey contra tu dama o tu torre y no
  puede capturarla. Las tablas se dan por logradas cuando la partida
  acaba en tablas, o cuando has hecho 30 jugadas y Stockfish, con su
  respuesta a la última, no ve victoria; si la ve, el final continúa.
  Unas tablas donde había que ganar, recibir mate o quedarte solo con el
  rey contra una dama o una torre que no puedes capturar lo terminan como
  no logrado.
- Los mates empiezan cada vez desde una nueva posición al azar; los demás
  finales, desde una posición conocida, desplazada por el tablero,
  reflejada o con los colores invertidos.
- **Otra vez** vuelve a plantear la misma posición, en cuanto se ha
  jugado una jugada. **Nueva posición** plantea otra posición del mismo final. Para
  entrenar otro final, elígelo en Partida nueva. Deshacer funciona
  también una vez terminado el final.
- Un final logrado una vez queda marcado en la lista; **Progreso** en el
  menú muestra los diez y puede restablecer las marcas.
- La pista muestra también en un final la jugada de Stockfish. Un final
  logrado con pista no queda marcado; **Otra vez** o **Nueva posición**
  empieza de nuevo sin ella.
- La evaluación y el análisis de la partida están desactivados en un
  final. Si empiezas una partida o cierras la
  aplicación, el final se conserva y vuelve tal como estaba cuando eliges
  Finales de nuevo.

## Chess960

- Con **Chess960** en Partida nueva, cada partida empieza desde una de
  las 960 posiciones iniciales, elegida al azar: las piezas de la
  primera fila están mezcladas, igual para ambos bandos, y los peones
  están como siempre. Funciona contra Stockfish, Maia u otra persona; la
  aplicación muestra el número de la posición.
- Maia solo aprendió de partidas de ajedrez normal. En Chess960 juega
  bastante más débil que la puntuación elegida; aun así, una puntuación más
  alta sigue jugando mejor que una más baja.
- Para enrocar, mueve el rey sobre su propia torre. Después, rey y torre
  quedan como en el ajedrez normal: en g1 y f1 o en c1 y d1. Si ninguna
  jugada normal del rey lleva a g1 o c1, también puedes mover el rey
  directamente allí.
  Al seleccionar el rey, la torre también muestra un punto
  verde: significa enroque, no capturar tu propia pieza.
- En un tablero electrónico, coloca las piezas como se ven en la
  pantalla; hasta que coincidan, se iluminan las casillas distintas.
  Enroca como recomiendan las reglas de la FIDE: levanta el rey, mueve la
  torre y deja el rey. Si rey y torre solo intercambian sus casillas, el
  Pegasus no nota la diferencia; haz ese enroque en la pantalla.

## Guardar y cargar partidas

- **Exportar PGN** en el menú entrega la partida entera en formato PGN,
  el que leen otros programas de ajedrez, también mientras hay una
  posición anterior en el tablero: en Android a la aplicación que elijas,
  en el escritorio como archivo. En Android, **Guardar PGN como archivo**
  la guarda en el lugar que elijas. Una partida importada conserva sus
  jugadores, evento, fecha y resultado.
- **Importar PGN** abre un archivo PGN; si hay una partida en curso,
  pregunta antes, porque la partida importada la sustituye. Si el archivo
  contiene varias partidas, elige una. La partida se carga en su última
  jugada; Deshacer jugada la recorre hacia atrás, y puedes seguir jugando
  desde cualquier punto. Un archivo cuya posición no se puede jugar, por
  ejemplo sin rey o con más piezas de las que puede producir una
  partida, se rechaza con una nota.
- También se leen las jugadas en notación larga (e2-e4) y los archivos
  solo con jugadas, sin encabezados. Una partida cuyo comentario o
  variante nunca se cierra se lee hasta ese punto, y una nota lo
  indica.

## Tableros electrónicos

MoveAPiece funciona con el DGT Pegasus y los Chessnut Air, Air+, Pro y Go
por Bluetooth, y con los DGT e-Board clásicos por USB o Bluetooth.

- Enciende el tablero y pulsa el botón del tablero (junto a Pista). Elige
  tu tablero de la lista; la aplicación reconoce el tipo por sí sola. En
  Android, permite el acceso Bluetooth cuando se pida; si el Bluetooth
  está desactivado, la aplicación pide activarlo.
- Las jugadas hechas en el tablero aparecen en la pantalla, y la
  respuesta del rival se ilumina en el tablero: hazla allí. Puedes seguir
  moviendo en la pantalla al mismo tiempo.
- Si las piezas no coinciden con la partida, una nota indica las casillas
  y los LED las señalan. La jugada de la aplicación espera hasta que el
  tablero esté bien.
- **Pegasus**: el tablero solo detecta que una casilla está ocupada, no
  con qué pieza. Las coronaciones se eligen en la pantalla. Si una captura
  no está clara, levanta brevemente la pieza de la casilla de destino.
  Una posición colocada en el tablero se puede adoptar en la aplicación de
  Android con una foto: elige «Tomar la posición del tablero» en el menú o
  toca la nota que aparece, y fotografía el tablero en ángulo, con todo el
  tablero en la imagen. Compara cada pieza de la posición leída con el
  tablero, toca una casilla para cambiarla y confirma. La foto se lee en
  tu dispositivo y no se guarda.
- **Chessnut**: el tablero reconoce cada pieza. Una posición colocada en
  el tablero se puede adoptar: toca o haz clic en la nota que aparece. El
  botón NEW GAME del tablero empieza una partida nueva; durante una
  partida, púlsalo dos veces.
- **DGT e-Board** (USB o Bluetooth): el tablero reconoce cada pieza; una
  posición colocada en él se puede adoptar como en un Chessnut. No tiene
  LED: la respuesta del rival y las casillas que hay que corregir se
  muestran en la pantalla. En Android, un DGT3000 o DGT XL conectado al cable del tablero muestra
  además los tiempos de la partida y la respuesta del rival hasta que
  esté en el tablero: pon el DGT3000 en la opción 25 y enciéndelo antes
  de conectar el tablero o de empezar una partida nueva. El tiempo de
  las blancas está a la izquierda; decide el reloj de la app: una jugada en el tablero lo cambia; la palanca y los botones del reloj no hacen nada. En Android, conecta un tablero USB (con un
  adaptador OTG) y permite que MoveAPiece lo use; el botón del tablero se
  conecta entonces directamente. Un tablero Bluetooth se empareja una vez
  en los ajustes de Bluetooth de Android y después aparece arriba en la
  lista. Un tablero USB con un Chessconnect Adapter (chessconnect.de/chessconnect-adapter) en su puerto no
  necesita cable hasta el dispositivo u ordenador: en ambas apps el adaptador aparece
  arriba en la lista como «Chessconnect Adapter». En el ordenador, ambos tipos aparecen arriba en la lista. En
  Linux, tu usuario debe estar en el grupo `dialout`, y un tablero
  Bluetooth necesita un enlace `rfcomm`.
- Pulsa de nuevo el botón del tablero para desconectarlo.

## Conviene saber

- MoveAPiece funciona totalmente sin conexión y no recoge datos; la
  política de privacidad está en el menú, en «Acerca de MoveAPiece».
- Si Stockfish se detiene, se vuelve a iniciar solo; si se detiene otra
  vez, la línea de estado lo dice, y tu próxima jugada, Deshacer jugada
  o Partida nueva lo intentan de nuevo.
- Al cerrar la aplicación, una partida, un entrenamiento o un ejercicio
  empezado se conserva; tras uno terminado, el próximo inicio empieza
  con lo último que elegiste en Partida nueva.
- La aplicación es software libre bajo la GPL. El código fuente, las
  versiones y el gestor de incidencias para preguntas y errores están en
  github.com/egdels/moveapiece.
- El sitio web es egdels.github.io/moveapiece (en inglés). «Acerca de
  MoveAPiece» en el menú lleva allí, al gestor de incidencias, a la
  política de privacidad y a las licencias, e indica la versión; en la
  aplicación para Android de Google Play también lleva a valorarla.
