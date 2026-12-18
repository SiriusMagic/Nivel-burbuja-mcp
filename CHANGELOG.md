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

