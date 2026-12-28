# Herramientas 1.3.0: Laboratorio

> **No probado en un teléfono real.** Pasa las pruebas en el ordenador, con señales inventadas; micrófono, cámara y sensor solo se
> pueden comprobar en un teléfono.

- **Nueva sección «Laboratorio»** con lo que hacían cuatro apps sueltas, ahora con el diseño de Herramientas:
  - **Sonar:** radar, distancia a la pared, vigilar movimiento y macizo o hueco por el golpe. Recuerda el sonido que mejor va en tu
    teléfono y se ajusta a la temperatura del aire.
  - **Sismógrafo:** vigila con la pantalla apagada y guarda cada sacudida; CSV y miniSEED para compartir. Pregunta antes de borrar.
  - **Revisar un motor:** vibración en mm/s, zona A–D y a qué se parece el problema. Se elige red de 60 o 50 Hz.
  - **Ver el aire:** calor y vibraciones que no se ven (Android 9 o más nuevo).
  - **Osciloscopio** con espectro y generador de tonos.
  - **Movimiento en video:** gravedad, velocidad y péndulo desde un video, con un ejemplo incluido.
- **Mediciones:** guarda también las de sonar, motor y video. La distancia del sonar sirve para rellenar un lado en Área.
- **Permisos:** el micrófono se pide solo al abrir Sonar u Osciloscopio. No se graba nada y sigue sin permiso de internet.
- **Tamaño:** el APK pasa de 4,0 a 7,3 MB. Las cuatro apps sueltas siguen en la Tienda mientras se prueba.
- **Modo MCP:** `level_lab_status`, `level_lab_events`, `level_machine_check` y `level_physics`; `level_measurements` trae las nuevas.
  Ninguna enciende el micrófono, la cámara ni el sismógrafo.

# Herramientas 1.2.0: cortes que gastan menos material

> **No probado en un teléfono real.** Pasa las pruebas en el ordenador, con listas de piezas inventadas.

- **Cortes de tablero, «Ahorrar tableros»:** nueva opción, y la que viene puesta. Prueba tiras a lo ancho, a lo alto y pieza a
  pieza, y se queda con lo que usa menos tableros; con el mismo número, deja las tiras, que son más fáciles de cortar. Todos los
  cortes van de lado a lado, como los hace una sierra de mesa. En 60 listas al azar: 203 tableros, frente a 222 con tiras a lo
  ancho y 208 con la mejor de las dos direcciones. Los planes guardados siguen con la dirección que tenían.
- **Cortes de listón:** además del método de antes, llena cada listón lo mejor posible y elige lo que gasta menos. Nunca usa más
  que antes; en 40 listas al azar ahorró un 0,8 %.
- **Rápido:** 500 piezas, el máximo, tardan menos de un cuarto de segundo en el ordenador.
- **Modo MCP:** `level_cut_sheets` acepta `direction: "auto"`, que ahora es lo normal si no se dice nada.

# Herramientas 1.1.1: lo que escribes sale sin claves y Arka con permiso que caduca

> **No probado en un teléfono real.** Pasa las pruebas en el ordenador, con datos inventados y ataques simulados.
>
> **Reduce el riesgo, no lo elimina.** Una app con permiso de **accesibilidad** puede leer la pantalla y tocar por ti: contra
> eso esta app no puede hacer nada. Los códigos en los nombres se reconocen por patrones: puede escaparse alguno.

**Fallos corregidos**
- **Lo que escribes salía tal cual:** una clave en el nombre de una captura, un formulario, un plan, un tubo, un material o un
  proyecto, o en una nota, le llegaba a la IA. Ahora sale como `••••••`, y tampoco se puede adivinar buscándola. Las medidas
  y los resultados no se tapan: los números son el trabajo de esta app.

**Lo que puede la IA**
- Nada cambia: **solo lee y calcula**. No borra, no guarda, no toma fotos y no recibe imágenes, así que no hay nada que confirmar.

**Órdenes de otras apps**
- Cualquier app puede abrir Herramientas, pero solo se muestra algo: nada se confirma, se borra ni se enciende desde fuera, y las
  órdenes no se repiten al volver desde las apps recientes.

**Conexión con Arka**
- **Solo tú la enciendes, dentro de Herramientas** (Ajustes › Conexión IPC con Gateway Hub).
- **Dura 1, 7 o 30 días** (7 de fábrica). **Al actualizar queda apagada** y la app lo explica una vez.
- **Toda petición va firmada**, siempre. Las versiones de Arka que no firman dejan de funcionar.

**Permiso nuevo:** notificaciones, solo para avisarte de que Arka quiere conectarse. Se pide una vez, al encender la conexión; si
dices que no, entra tú en Ajustes para renovarla.

**Lo que pierdes:** encender de nuevo la conexión cada cierto tiempo.

# Herramientas 1.1.0: doblado de tubo EMT y calculadoras de obra

**No probado en un teléfono real:** todo lo de esta versión está probado con pruebas automáticas y capturas de pantalla
simuladas. El PDF de la hoja del tubo no se puede escribir en ese simulador: allí solo se probó la misma hoja como imagen.
Antes de cortar material, haz un doblez de prueba y compara.

- **Doblado EMT** (tarjeta nueva, la primera de Inicio): se dibuja el recorrido con flechas grandes (arriba, abajo,
  izquierda, derecha, al frente y atrás) y las pulgadas de cada tramo («12 3/8»; también cm o mm). Curvas de 90° o de
  22,5°, 30°, 45°, 60° y libre. Se añade, edita, reordena, borra y deshace.
  - **Dibujo** con el radio real, vista de frente y **3D que se gira con el dedo**, y **animación** paso a paso.
  - **Resultado:** largo a cortar y, por curva, dónde va la **marca de la flecha de la dobladora** (con la toma ya
    descontada), dónde empieza la curva, el ángulo y cuánto y hacia dónde girar el tubo.
  - **Mi dobladora:** 1/2 (toma de 5″), 3/4 (6″) y 1 (8″) primero; 1 1/4, 1 1/2 y 2 aparte. Toma, radio, diámetro y
    zapata se cambian, y **«Calibrar mi dobladora»** los saca de un doblez de prueba.
  - **Asistentes:** 90° (stub), desvío, silla de 3 y de 4 puntos y espalda con espalda.
  - **Avisos:** tramo más corto que la toma o el radio, más de 360° entre registros (NEC 358.26), tubo más largo que la
    pieza y dónde cae el cople, tubo que se cruza y vuelta de 180°. Si no se puede doblar, no da marcas.
  - Hasta 100 tubos guardados: con la lista llena avisa y no guarda otro; nunca borra uno por su cuenta. Lo mismo en la
    lista de materiales (500) y los proyectos (100).
  - Se guarda con nombre y se comparte la hoja como imagen o PDF. La medida puede ir a la espalda, al eje o al interior.
  - Arka: `level_emt_bend` y `level_emt_routes`. «Dobla un stub de 12 pulgadas en tubo de media», «desvío de 6
    pulgadas a 30 grados en tres cuartos a 40 pulgadas del extremo», «¿dónde marco el tubo Cuadro?».
- **Calculadoras de obra** (27, en 13 grupos, todas con la misma pantalla: dibujo con sus medidas, resultado, datos y
  cómo se calcula): áreas y volúmenes; losa, zapata y columnas con sacos; Ohm, potencia, caída de tensión y llenado de
  tubo EMT; escalera; montantes y placas; pendiente, cabio y superficie de techo; bloque y mortero; azulejo y juntas;
  pintura; grava y excavación; caída de tubo, desvío simple, rodado y curvas concéntricas; balaustres; y **¿Cabe?** (un
  mueble por una puerta o por la esquina de un pasillo). Las de norma avisan: «comprueba la norma local; no sustituye a
  un electricista ni a un técnico».
  - **Valores típicos:** debajo de cada dato que solo es una cifra habitual pone «Valor típico», hasta que escribas el tuyo
    (`level_build_calc` también lo dice).
    - *Mira el dato de tu producto:* lo que rinde el saco (losa, zapata, columnas), alto y ancho de la placa, grueso de la
      cumbrera, lo que cubre el paquete de techo, largo, alto y grueso del bloque, largo, ancho y grueso del azulejo,
      piezas por caja, rendimiento de la pintura, densidad de la grava, ancho del balaustre y diámetro de «otro» cable.
    - *Depende de tu obra y de la norma local:* desperdicio, contrahuella y huella, separación de montantes, filas de
      soleras, juntas del bloque y del azulejo, manos de pintura, esponjamiento de la tierra, hueco entre balaustres y
      pendiente del tubo.
  - Lo que ya existía se enlaza: Área por puntos, Cortes de listón, Doblado EMT y la **altura por ángulo** del Metro.
  - Arka: `level_build_calc`. «¿Cuántos sacos para una losa de 4 por 3 metros y 10 centímetros?», «caída de tensión a 30
    metros con 15 amperios en cable 12», «¿cabe un sofá de 200 por 90 por 80 por una puerta de 75?».
- **Habitación a mano:** las paredes una a una con flechas y su medida; la última se cierra sola y pasa al **Plano**.
  - Arka: `level_room`. «Cuarto: derecha 4 metros, arriba 3, izquierda 4: ¿qué superficie tiene?».
- **Lista de materiales:** a mano o desde el resultado de una calculadora; se marca lo comprado y se comparte en CSV.
  - Arka: `level_materials`. «¿Qué me falta por comprar?».
- **Proyectos:** un nombre que junta tubos, cortes, formularios, mediciones, capturas y materiales ya guardados.
  - Arka: `level_projects`. «¿Qué hay en el proyecto Cocina?».
- **Inicio:** **buscador** (también encuentra cada calculadora, sin importar tildes) y **favoritos** con la estrella.
  - Sin herramienta para Arka: solo ordenan la pantalla del teléfono; no hay nada que leer ni calcular.
- **Lo guardado ya no se pierde al llenarse una lista.** Hasta la 1.0.0, al llegar al máximo se borraba lo más viejo sin
  avisar en Mediciones (500), Formularios (100) y planes de corte e ingletes (100 entre los tres). Ahora avisa, no guarda
  el nuevo y conserva todo lo demás. Un plan sin nombre toma el primer «Plan N» libre y nunca reemplaza a otro. Lo
  guardado con la 1.0.0 se abre igual.
- **De dónde salen los números de tabla.** Comprobados solo en fuentes secundarias: diámetro del EMT de 1/2 y 3/4, radio
  de 1/2, 3/4, 1, 1 1/2 y 2, área interior del EMT, área de los cables THHN de 14 a 6, límite de llenado del 40 % (tres cables o más), resistencia del
  cobre de 14, 12 y 8. Los límites del 53 % (un cable) y 31 % (dos) son los de NEC cap. 9, tabla 1, pero no se pudieron
  confirmar en línea. La toma de 1/2, 3/4 y 1 es la del dueño. **Sin comprobar, puestos como valores típicos que se
  pueden cambiar:** diámetro de 1, 1 1/4, 1 1/2 y 2; radio de 1 1/4; toma de 1 1/4, 1 1/2 y 2; largo recto de la zapata;
  rendimiento del saco; densidad de la grava; esponjamiento; hueco entre balaustres. El cable de más de 6 AWG se pone por
  su diámetro.

# Herramientas 1.0.0: «Nivel» pasa a ser una caja de herramientas

- **Nombre nuevo: Herramientas.** El icono de fábrica es la **mochila** (la foto del dueño; con contorno propio para
  los iconos temáticos). Los demás iconos siguen en Ajustes › Temas.
  - **Se mantienen** el paquete `com.zirakusa.nivel`, la firma y los nombres `level_*` de MCP (también en las
    herramientas nuevas): así la 1.0.0 se instala encima de la 0.10.0 sin desinstalar ni perder ajustes ni
    mediciones, y Arka sigue encontrando las herramientas de siempre.
- **Inicio: cuadrícula «Herramientas».** Tarjetas por grupos (Nivel, Medir, Metro AR, Taller, Guardado) con un dibujo
  propio, el nombre y un ejemplo. Barra inferior: Inicio, Nivel, Ángulo, Regla y Ajustes; «Atrás» sube un paso hasta
  Inicio.
- **Unidad de longitud** (Ajustes): mm, cm, m, in, ft o yd en toda la app.
- **Metro AR completo (beta, sin probar todavía en un teléfono real):** nueve modos (línea, altura, ángulo, distancia,
  polilínea, rectángulo, círculo, área y volumen), **Deshacer**, **arrastrar** los puntos de una figura terminada,
  **linterna**, **«Cómo medir»**, avisos de poca luz, movimiento rápido o falta de textura, y **Captura**: la foto con
  las medidas dibujadas, guardada en el teléfono. Área con la fórmula del cordón (también cóncavas) y volumen = base ×
  altura. «→ Plano» lleva un área al Plano.
  - Arka: `level_ar_shapes`. «¿Cuánto mide lo que estoy midiendo con Metro AR?», «superficie de un suelo con esquinas
    (0,0,0), (4,0,0), (4,0,3) y (0,0,3)».
- **Capturas:** carpetas, búsqueda, orden (recientes, antiguas, A–Z, Z–A), renombrar, mover, compartir, guardar PNG y
  **papelera de 30 días**. Todo en el teléfono.
  - Arka: `level_captures` (títulos, carpetas y medidas; nunca la imagen). «¿Qué capturas tengo en la carpeta Cocina?».
- **Calculadora de obra:** medidas con unidades, fracciones y pies-pulgadas; analizador propio sin `eval`.
  - Arka: `level_calc`. «Calcula 5 pies 7 y 3/8 más 32 centímetros», «¿cuánto es 2,4 m por 3,1 m?».
- **Conversor** de 11 categorías (longitud, área, volumen, masa, temperatura, velocidad, presión, fuerza, potencia,
  caudal y ángulo, también % y mm/m).
  - Arka: `level_convert`. «Convierte 30 psi a bar», «¿cuántos grados son un 8 % de pendiente?».
- **Cortes de listón:** piezas en barras de stock con el corte de la sierra, el desperdicio y CSV.
  - Arka: `level_cut_boards`. «¿Cuántos listones de 2440 necesito para 6 piezas de 900?».
- **Cortes de tablero:** piezas en tableros por tiras, con giro o respetando la veta, dibujadas y en CSV.
  - Arka: `level_cut_sheets`. «¿Cuántos tableros de 2440 × 1220 para 8 piezas de 600 × 400?».
- **Ingletes:** corte para una esquina, polígonos de N lados, molduras de techo y **«Del inclinómetro»**.
  - Arka: `level_miter`. «¿A qué ángulo corto un inglete para una esquina de 135°?», «inglete y bisel de una moldura
    de 38° en esquina de 90°».
- **Anotar foto o PDF:** escala o perspectiva (4 esquinas de un rectángulo real), líneas, ángulos y áreas; PNG o PDF.
  La foto se lee en memoria y no sale del teléfono salvo que la guardes.
  - Arka: `level_photo_measure` (con píxeles dados; la app no envía la foto). «En una foto, si estos dos puntos son
    1 m, ¿cuánto mide esta línea?».
- **Formularios:** campos de medida, ángulo, número, texto, sí/no, opción, varias y fórmula, con objetivo y tolerancia;
  filas, CSV y PDF.
  - Arka: `level_forms`. «¿Qué superficie tienen las ventanas del formulario Ventanas?».
- **Plano:** puertas, ventanas y grosor de muro, y **DXF** (capas MUROS, PUERTAS, VENTANAS y COTAS) además de PNG, PDF
  y SVG.
  - Arka: `level_plan` acepta `openings`, `wall_thickness_m`, `format` = `svg` | `dxf` y `unit`. «Hazme el plano en
    DXF de un cuarto de 4 por 3 con una puerta de 80 cm».
- **Metro AR, más:** una **×** en la etiqueta de cada figura la borra sola. Avisos de **demasiado cerca** y de **ángulo
  muy tendido** al momento, y sin superficie, tras 5 s y luego cada 5 s, el motivo más probable (poca luz por la
  estimación de ARCore, movimiento rápido por la velocidad de la cámara, falta de detalle). En **Volumen**, apuntando
  casi al techo (más de 78°) la altura se sostiene en 0,7 × la última buena (mín. 2 cm) y la caja no se dibuja; la
  altura cuenta desde 5 cm.
  - Arka: `level_ar_shapes` devuelve `advice` y `height_held`. «¿Por qué no mide Metro AR?».
- **Capturas, más:** **Galería** (Imágenes/Herramientas, con MediaStore, sin permisos, Android 10 o más nuevo), vista
  en **rejilla o lista**, y **selección** (mantener pulsado) para mover o eliminar varias, **«Marcar todo»** lo que se
  ve y guardar en la **galería** todas las fotos elegidas (con las de las carpetas marcadas). Sin herramienta MCP nueva:
  son cambios en el teléfono y las herramientas solo leen; `level_captures` ya lista lo que hay.
- **Formularios, más:** campo **Conversión** (otro campo mostrado en la unidad elegida), **bloquear campo**,
  **duplicar, copiar y pegar** filas y campos, instrucciones por campo e **informe PDF** con portada y conclusión
  opcionales. El diseño de las páginas (posiciones, cortes de tabla de 28 filas, textos recortados, pie «n/total») se
  calcula aparte en `data/FormReport`, con su prueba; el PDF solo lo dibuja.
  - Arka: `level_forms` devuelve `locked`, `converts`, `instructions`, `cover` y `conclusion`. «¿Cuánto miden en
    pulgadas los anchos del formulario Ventanas?».
- **Anotar foto o PDF, más:** **texto**, **flechas**, **color y grosor** del trazo y **girar 90°** la página.
  - Arka: herramienta nueva `level_annotation` (la foto abierta: tamaño, página, escala y cada nota con su medida;
    nunca la imagen). «¿Qué he anotado en la foto?».
- **Guardar con nombre** planes de corte (listón y tablero) e ingletes, en el teléfono.
  - Arka: herramienta nueva `level_saved_plans` (lista, o un plan calculado de nuevo). «¿Cuántos listones lleva el
    plan Zócalos?».
- **Calculadora: redondeo** exacto, a 0–3 decimales o a fracción de 1/2 a 1/64.
  - Arka: `level_calc` acepta `decimals` y devuelve `rounded`. «Redondea 7,4 pulgadas a octavos».
- **Inglés:** «AR Tape» como nombre propio de Metro AR; el texto de privacidad dice lo mismo que el español (IPC
  firmado con Gateway Hub; nada de tokens ni relay).
- **Privacidad:** sigue sin permiso de internet, anuncios, estadísticas, cuentas ni servidor. Las capturas y los
  formularios se guardan solo en el teléfono, fuera de las copias.
- **Fuera de esta versión** (motivo en `ROADMAP.md`): visor 3D, vídeo, escáner de QR y documentos, etiquetas, dictado
  (ya lo hace Notas) y los aparatos Bluetooth de otras marcas.

# Nivel 0.10.0: plano de la habitación y Metro AR (beta)

- **Plano** (Área por puntos › icono de mapa): la forma dibujada como plano en una hoja A4, con cuadrícula, la
  medida de cada lado, las esquinas A, B, C…, la escala y el área. Con la **altura del techo** también da los m² de
  **paredes** (perímetro × altura, para pintura o cerámica) y el **volumen** (m³, para el aire acondicionado).
  - Se guarda como **PNG, PDF o SVG** donde elijas con «Guardar como» de Android (Descargas, Drive…). Nivel sigue
    sin permiso de internet y no envía nada.
- **Metro AR (beta, para testers)** (Cámara › Metro › «Metro AR»): usa ARCore de Google, que sigue el teléfono en el
  espacio. Mide del teléfono a **cualquier superficie** (pared, techo, tejado, suelo), no solo al suelo.
  - Con la profundidad de ARCore, en los teléfonos que la tienen, sirve en cualquier superficie con textura; sin ella,
    en las superficies planas que reconozca.
  - **«Marcar»** y apuntar a otro punto: la cinta entre los dos (recta, horizontal, altura) y la **pendiente**, por
    ejemplo de un tejado.
  - «＋ Punto» pone la esquina en Área por puntos con su posición real; «＋ Lado» anota la cinta como lado.
  - Solo aparece si el teléfono admite ARCore. Si falta «Servicios de Google Play para RA», Play Store lo ofrece. ARCore
    es de Google y se rige por su política de privacidad (lo dice la pantalla); Nivel no guarda ni envía imágenes.
  - Sin probar aún en teléfonos reales: está en beta para que los testers digan cómo mide.
- **Arka:** herramientas nuevas `level_plan` (el plano en SVG con área, paredes y volumen; solo calcula) y
  `level_ar_tape` (lo que mide Metro AR mientras está abierto; solo lee).

# Nivel 0.9.0: área por puntos y metro al techo

- **Área por puntos** (Regla › «Área por puntos», página propia): m², perímetro, cada lado y un dibujo a escala.
  - **Puntos:** escribe las esquinas (x, y en metros) en orden; sirve para triángulos, cuartos en L o figuras de hasta
    50 esquinas. Avisa si los lados se cruzan o los puntos están en línea.
  - **Triángulo por lados:** a, b y c (fórmula de Herón), con el ángulo opuesto a cada lado.
  - «Guardar» lo deja en Mediciones («12,00 m²  ⟲ 14,00 m»).
- **Con el metro, sin escribir** (Cámara › Metro):
  - **«＋ Lado»:** la distancia que marca el metro pasa al lado a, luego al b y luego al c.
  - **«＋ Punto»:** quieto en un sitio, apunta a cada esquina en orden. Nivel usa la distancia y cuánto giraste el
    teléfono (giroscopio, sin brújula) para colocar la esquina. Debajo se ve cuántos puntos van y los m²; tocarlo abre Área.
- **Metro al techo:** «Suelo | Techo» en el Metro. En «Techo» apuntas a un punto del techo y da la distancia por el
  suelo hasta debajo de él, con su ±. La altura del techo se pone con − / + o se mide: en «Suelo», «Fijar base» al pie de
  una pared, apuntar a donde la pared toca el techo y «Es el techo».
- **Pendiente de un techo o una rampa:** Cámara › Horizonte lo explica: gira el teléfono hasta que la línea siga el
  borde; el número es su ángulo.
- **Arka:** herramienta nueva `level_area` (solo calcula: puntos, o a/b/c, o ancho y largo). `level_distance` acepta
  `surface` = `ceiling` y `ceiling_height_m`. `level_measurements` devuelve `area_m2` y `perimeter_m` en las áreas.
  Frases: «área de un triángulo de 3, 4 y 5», «cuántos metros cuadrados tiene un cuarto de 3 por 4», «a qué distancia
  está el techo».

# Nivel 0.8.0: metro sin láser

- **Cámara › Metro:** mide distancias y alturas sin láser. Indicas a qué altura sostienes el teléfono (1,40 m de
  fábrica, con − y +), apuntas la mira al pie del objeto, donde toca el suelo, y Nivel calcula la distancia con la
  inclinación de la cámara (distancia = altura ÷ tan(ángulo)). Muestra el margen de error («± 2 cm» cerca, más lejos
  crece). Con «Fijar base» y apuntando a lo alto del objeto, da su altura. Se guarda en Mediciones («↔ 3,24 m ↕ 1,85 m»).
- Funciona en cualquier teléfono, sin internet ni permisos nuevos (la misma cámara de la pestaña). La precisión depende
  de la altura indicada y del sensor: es buena hasta unos 5–8 m.
- **Arka:** herramienta nueva `level_distance` (solo lectura: la distancia a la que apunta la mira, con su ±) y
  `level_measurements` devuelve `distance_m` y `height_m` en las mediciones del metro. Frase: «a qué distancia está».

# Nivel 0.7.3

- **Cámara que no abre:** si otra app la usa, no hay cámara trasera o falla, la pestaña Cámara lo dice con «Volver» y «Reintentar» en vez de quedarse en negro.

# Nivel 0.7.2

- **La burbuja ya no cruza la pantalla al girar el teléfono:** la posición se calcula con el teléfono en su sitio y se gira después.
- Sin herramienta MCP nueva: es solo dibujo.

# Nivel 0.7.1: arreglos en horizontal

- **Teléfono en horizontal:** las pestañas pasan a una columna a la izquierda y cada pantalla pone sus partes una al lado
  de la otra, sin taparse:
  - **Nivel:** el tubo vertical y el nivel redondo (ya no se cortan) a la izquierda; botones, tubo horizontal, X/Y y
    «Calibrar» a la derecha.
  - **Plomada:** el ángulo a la izquierda (con «Ver con la cámara» debajo) y la plomada a la derecha con toda la altura.
  - **Inclinómetro:** inclinación a la izquierda, la diana en el centro y el giro y la referencia a la derecha.
  - La muesca de la cámara y la barra de navegación ya no tapan nada.
- **En vertical:** la pesa de la plomada ya no toca el botón «Ver con la cámara».
- Sin herramienta MCP nueva: es solo dibujo.

# Nivel 0.7.0: plomada e inclinómetro sobre la cámara

- **Plomada e inclinómetro con la cámara de fondo:** la imagen de la cámara queda detrás de la plomada y del ángulo,
  con un velo oscuro para leer los números. Si no has permitido la cámara, aparece **Ver con la cámara** y pide permiso.
  Las imágenes no se guardan ni salen del teléfono.

# Nivel 0.6.0: conexión IPC con Gateway Hub

- **Sin Modo MCP, relay ni tokens:** las herramientas de Nivel solo llegan a **Arka (Gateway Hub)** por IPC nativo de
  Android firmado (`FAMILIA.md` §3): solo el paquete oficial de Arka con la misma firma, cada petición firmada con
  HMAC-SHA256 por sesión y sin puertos ni enlace público.
- **Ajustes › «Conexión IPC con Gateway Hub»:** un interruptor (apagado de fábrica), «Ir al Hub» y las últimas llamadas
  (cuándo, qué herramienta, resultado; nunca argumentos ni respuestas). Si Arka deja de llegar a Nivel, enciéndelo.
- Se borran del teléfono el token y la clave del relay que guardaba la versión anterior.
- **Sin permiso de internet:** Nivel ya no lo necesita.

# Nivel 0.5.0

- **Historial de accesos del Modo MCP:** cada petición que llega por el enlace público, o desde otra app del
  teléfono, queda anotada: cuándo, desde qué dirección, la respuesta (401 token equivocado, 429 demasiadas…) y qué
  herramienta se pidió; nunca el token ni los argumentos. Las últimas 200, solo en el teléfono y fuera de copias.
  Solo Arka (misma firma) lo lee y lo muestra en MCP › Puertos, con aviso si alguien insiste. Esta app no abre
  ningún puerto: solo el hub, con su token, llega a ella por el relay.

# Nivel 0.4.0

- **Ajustes de Stone, compartidos por toda la familia** (módulo `familia`, el mismo código en todas las apps): Ajustes
  suma **Personalización** (Temas y personalización, **Pantalla inmersiva**, Idioma), **Sistema** (Modo MCP, que abre Arka) y **Ayuda y
  acerca de Nivel** (**Opiniones y sugerencias**, **Sobre Nivel**).
- **Temas y personalización** en su propia página, como en Stone: vista previa en vivo, tema, color de acento con la
  paleta y el mezclador **«Mío»** (cualquier color), **tamaño de letra**, icono de la app y «Restablecer personalización».
- **Nueva: Pantalla inmersiva**: oculta las barras del sistema en toda la app (apagada de fábrica). Android las muestra
  un instante al deslizar desde el borde.
- **Nuevo: Idioma** dentro de la app (Español o English); se abre de nuevo en el elegido.
- **Nueva: Opiniones y sugerencias** (de Stone): reportar error (con categoría), sugerir función o enviar opinión, hasta
  4 capturas y, si quieres, versión, Android y pantalla. Nada se envía solo: eliges la app para compartirlo.
- **Nuevo: Agitar para reportar** (encendido de fábrica, se apaga en Opiniones y sugerencias): una sacudida deliberada
  abre «Reportar error» con la captura de lo que estabas viendo ya adjunta (queda en la memoria temporal de la app).
- **Nueva: Sobre Nivel**: icono, versión, Calificarnos (GitHub), Política de privacidad, Términos de servicio y Licencias
  de código abierto.

