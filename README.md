# Herramientas (antes «Nivel»)

Caja de herramientas de obra para Android, con fondo azul marino de curvas de nivel y acento lima: nivel de burbuja,
metro con la cámara y con ARCore, plano, doblado de tubo EMT, calculadoras de obra, conversor, cortes, ingletes, medidas sobre fotos y
formularios. Parte de la familia de Stone, Luma, Calculadora, Notas y Filem: tu IA (Claude, ChatGPT…) puede **leer y
calcular** con ella por MCP.

La app se llamó «Nivel» hasta la 0.10.0. Mantiene el paquete `com.zirakusa.nivel`, la firma y los nombres `level_*`
de MCP, para que se actualice sin desinstalar y Arka no se rompa (ver `CHANGELOG.md`).

## Estado (1.3.0)

Al abrir, **Herramientas**: buscador, favoritos (la estrella de cada tarjeta) y una cuadrícula de tarjetas por grupos, cada
una con su dibujo, su nombre y un ejemplo.
Barra inferior: **Inicio, Nivel, Ángulo, Regla** y Ajustes. Icono de fábrica: la **mochila** (en Ajustes › Temas se
puede volver a los demás).

### Obra (nuevo en 1.1.0, sin probar aún en un teléfono real)

- **Doblado EMT:** el recorrido con flechas y pulgadas (o cm, mm); dibujo con el radio real, 3D que se gira y animación;
  largo a cortar, marca para la flecha de la dobladora, ángulo y giro de cada curva. «Mi dobladora» editable y con
  calibración (de fábrica: toma de 5″ en 1/2, 6″ en 3/4 y 8″ en 1). Asistentes de 90°, desvío, sillas y espalda con
  espalda; avisos cuando no se puede doblar; se guarda y se comparte en imagen o PDF.
- **Calculadoras** en 13 grupos: áreas, concreto, electricidad, escaleras, paredes, techos, bloque, pisos, pintura,
  terreno, plomería, balaustres y **¿Cabe?**. Cada una enseña su dibujo, su resultado y cómo se calcula. Los valores
  típicos se pueden cambiar; no sustituyen a la norma local ni a un electricista.

### Nivel

- **Nivel:** tubos X e Y y ojo de buey; burbuja en acento dentro de ±0,5°; **Calibrar** y linterna.
- **Plomada**, **Inclinómetro (Ángulo)** con cara frontal o trasera, y **Horizonte** sobre la cámara.

### Medir

- **Regla** en pantalla (cm o pulgadas a tamaño real).
- **Metro** con la inclinación de la cámara (suelo o techo), con su ±.
- **Habitación a mano:** las paredes una a una con flechas y su medida; pasa al Plano.
- **Área por puntos** (esquinas o triángulo por lados) y **Plano** A4 con paredes y volumen; ahora con **puertas,
  ventanas y grosor de muro**, y se guarda como **PNG, PDF, SVG o DXF** (capas MUROS, PUERTAS, VENTANAS, COTAS).

### Metro AR (beta, sin probar aún en un teléfono real)

Con ARCore de Google (solo aparece si el teléfono lo admite). Nueve modos: **línea, altura, ángulo, distancia,
polilínea, rectángulo, círculo, área y volumen**. ＋ pone el punto bajo la mira; **Deshacer**; un punto de una figura
terminada se puede **arrastrar** y la **×** de su etiqueta la borra; avisos de luz, movimiento, detalle, **demasiado
cerca** y **ángulo muy tendido**; en Volumen la altura se sostiene si el teléfono apunta casi al techo; **linterna**; **«Cómo medir»**; **Captura** guarda la foto con las medidas dibujadas
en **Capturas**. El área usa la fórmula del cordón (en 3D, también figuras cóncavas) y el volumen es base × altura. Un
área terminada pasa al Plano con «→ Plano». Toda la matemática está en `data/` con pruebas; ARCore solo da los puntos.

### Taller

- **Calculadora de obra:** medidas con unidades, fracciones y pies-pulgadas («5' 7 3/8" + 32 cm»); resultado en la
  unidad elegida y en pies-pulgadas, con **redondeo** a decimales o a fracción (1/2 a 1/64). Analizador propio, sin `eval`.
- **Conversor:** longitud, área, volumen, masa, temperatura, velocidad, presión, fuerza, potencia, caudal y ángulo
  (también % y mm/m).
- **Cortes de listón** (piezas en barras, desperdicio) y **Cortes de tablero** (piezas en tableros, con giro o veta;
  «Ahorrar tableros» elige el reparto que gasta menos, siempre con cortes de lado a lado);
  dibujados y en CSV; se pueden **guardar con nombre**.
- **Ingletes:** corte para una esquina, polígonos de N lados, molduras de techo (ángulo de apoyo) y botón «Del
  inclinómetro»; también se guardan con nombre.
- **Anotar foto o PDF:** escala (dos puntos de largo conocido) o perspectiva (las 4 esquinas de un rectángulo real);
  líneas, ángulos, áreas, **flechas y texto** con color y grosor; **girar** la página; se guarda como PNG o PDF. La foto se lee en memoria y no sale del teléfono.

### Laboratorio (nuevo en 1.3.0, sin probar aún en un teléfono real)

Reúne cuatro apps que estaban sueltas (Sonar, Seismic, Wind y Phys) con su mismo motor. Solo aparece en teléfonos ARM.

- **Sonar:** con el altavoz y el micrófono. Radar de ecos, distancia a una pared, vigilar si algo se mueve y distinguir por
  el golpe si es macizo o hueco. «Probar este teléfono» busca el sonido que mejor le va y lo recuerda.
- **Sismógrafo:** vigila con la pantalla apagada (con su notificación) y guarda cada sacudida; se ve la onda y se comparte en
  CSV o miniSEED. No es una alarma.
- **Revisar un motor:** 60 segundos apoyado en él; da los mm/s, la zona A–D de ISO 10816-1 y si parece desbalance,
  desalineación u holgura. Compara antes y después. Es una guía.
- **Ver el aire** (Android 9 o más): el calor y las vibraciones pequeñas delante de un fondo con textura.
- **Osciloscopio:** la onda del micrófono, su espectro y un generador de tonos.
- **Movimiento en video:** sigue un objeto y da su aceleración, velocidad o el periodo de un péndulo; trae un ejemplo.

### Guardado

- **Proyectos** (juntan lo ya guardado bajo un nombre) y **Lista de materiales** (a mano o desde una calculadora, con
  casillas y CSV).
- **Formularios:** campos de medida, ángulo, número, texto, sí/no, opción, varias, **fórmula** (con los otros campos
  por su nombre) y **conversión**, objetivo, tolerancia, instrucciones y **bloqueo**; filas y campos se duplican, copian
  y pegan; **CSV** e **informe PDF** con portada y conclusión opcionales.
- **Capturas:** carpetas, búsqueda, orden, **rejilla o lista**, **selección** («Marcar todo») para mover, borrar o
  guardar en la galería varias y **papelera de 30 días**; compartir, guardar como PNG o en la **galería** (Android 10 o más nuevo).
- **Mediciones guardadas**, como antes.

### Unidades

Ajustes › **Unidad de longitud**: mm, cm, m, in, ft, yd, en toda la app (Metro, Área, Plano, Metro AR, Capturas,
Formularios, Calculadora). La pendiente sigue en °, % o mm/m.

### Herramientas para Arka (IPC firmado)

Todas solo leen o calculan; ninguna escribe en el teléfono. Mismo canal IPC con Gateway Hub (módulo `level_`).

| Herramienta | Qué hace |
|---|---|
| `level_reading` | Inclinación en vivo (X, Y) después de calibrar, con la pendiente. |
| `level_calibration` | El cero puesto con «Calibrar». |
| `level_measurements` | Mediciones guardadas, de la más nueva a la más vieja. |
| `level_distance` | Lo que mide el Metro: distancia, con su ±; también al techo. |
| `level_area` | Área y perímetro por puntos, por lados (a, b, c) o por ancho y largo. |
| `level_plan` | El plano en SVG o DXF con área, paredes, volumen, puertas y ventanas. |
| `level_ar_tape` | Lo que mide Metro AR mientras está abierto. |
| `level_ar_shapes` | Las figuras de Metro AR en vivo (con el aviso del entorno), o calcula una figura con puntos dados. |
| `level_captures` | Las capturas guardadas (carpetas, títulos y medidas; nunca la imagen). |
| `level_forms` | Los formularios y sus filas con las fórmulas calculadas. |
| `level_calc` | La calculadora de obra, con redondeo. |
| `level_convert` | El conversor de unidades. |
| `level_cut_boards` | Cortes de listón. |
| `level_cut_sheets` | Cortes de tablero. |
| `level_miter` | Ingletes y molduras. |
| `level_photo_measure` | Medidas sobre una foto con escala o perspectiva (con píxeles dados). |
| `level_annotation` | La foto o página abierta en «Anotar»: tamaño, página, escala y sus notas (nunca la imagen). |
| `level_saved_plans` | Planes de corte e ingletes guardados con nombre, o uno calculado de nuevo. |
| `level_emt_bend` | Doblado EMT: del recorrido (o un asistente) al largo a cortar y las marcas, con «Mi dobladora». |
| `level_emt_routes` | Los tubos EMT guardados con nombre, o uno con sus marcas. |
| `level_build_calc` | Las calculadoras de obra: la lista con sus datos, o el resultado de una. |
| `level_room` | Habitación a mano: área, perímetro, pared que cierra, esquinas y volumen. |
| `level_materials` | La lista de materiales. |
| `level_projects` | Los proyectos y lo que junta cada uno. |
| `level_lab_status` | Laboratorio: si el sismógrafo vigila, cuántas sacudidas hay y las últimas medidas de sonar, motor y video. |
| `level_lab_events` | Las sacudidas guardadas, o una por su nombre. |
| `level_machine_check` | Zona A–D de un motor por sus mm/s y tamaño, y en qué frecuencias mirar según sus RPM. |
| `level_physics` | Péndulo, caída libre, velocidad del sonido y distancia por eco. |

### Privacidad

Sin anuncios, estadísticas, cuentas, servidor ni permiso de internet (solo cámara; micrófono, que se pide al abrir Sonar u Osciloscopio y no graba nada; y notificaciones, para Arka y el Sismógrafo). Ajustes, mediciones, capturas,
formularios, tubos, materiales y proyectos se quedan en el teléfono, fuera de las copias en la nube. Las sacudidas del Sismógrafo también, hasta que las borres. Solo se guarda una foto cuando tocas «Captura» en
Metro AR. ARCore es de Google y se rige por su política de privacidad.

APK: [`android/Herramientas-1.3.0.apk`](android/Herramientas-1.3.0.apk) (`com.zirakusa.nivel`, firmado como Stone y
Gateway Hub).

## Compilar y probar

```bash
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

## Siguiente

Ver [`ROADMAP.md`](ROADMAP.md).
