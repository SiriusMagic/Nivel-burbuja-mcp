# Arquitectura de Nivel

Carpeta = package (`android/app/src/main/java/com/zirakusa/nivel/`):

| Carpeta | Qué hay |
|---|---|
| `data/` | Lógica pura, con pruebas. `Tilt` y `Angles` (ángulos X/Y de cada eje desde el vector de gravedad, giro de la cámara, ejes según la rotación de la pantalla, posición de la burbuja), `LowPass` (suavizado); `Slope` (`SlopeUnit` grados/%/mm por m y `Format`: «02,8°», «4,9 %», «-0,9°» con coma decimal); `Plumb` (desvío de la plomada, inclinación y giro del inclinómetro por cara frontal o trasera) y `Pendulum` (balanceo amortiguado); `Ruler` (mm y pulgadas ↔ píxeles con `xdpi`/`ydpi`, marcas); `Distance` (metro sin láser: inclinación de la cámara, distancia al pie = altura ÷ tan, altura del objeto y su ±; «Techo»: lo mismo hacia arriba con la altura del techo); `Area` (área por puntos: polígono por esquinas con la fórmula del cordón, triángulo por lados con Herón, rectángulo, lados que se cruzan, ángulos; dirección de la cámara y punto en polares para «＋ Punto»); `Plan` (el plano: hoja A4 con cuadrícula, lados, esquinas, escala y totales; paredes y volumen con la altura del techo; SVG con el texto escapado); `Tape` (Metro AR: cinta entre dos puntos en el espacio, recta, horizontal, altura y pendiente; punto en el plano); `Settings` (ajustes tipados sobre `KeyValues`; `SharedValues` = preferencias «nivel») y `Measurements` (`MeasurementStore`: «Guardar medición», JSON en las mismas preferencias, máx. 500; modos nivel, plomada, inclinómetro, metro y área). |
| `ui/` | `AreaState` (lo escrito en Área: puntos o lados, lo que se anota desde el metro o Metro AR, y el plano), `ArState` (Metro AR: estado de ARCore, punto apuntado, distancia y marca) y `LevelState` (único dueño del estado: gravedad suavizada en ejes de pantalla y todo lo que se mide con ella, calibración, ajustes, mediciones, pestaña y página) y `NivelApp` (barra inferior: Nivel, Plomada, Ángulo, Regla, Cámara, Ajustes; páginas «Conexión IPC con Gateway Hub» y Mediciones guardadas). |
| `ui/screens/` | `LevelScreen` (tubos, ojo de buey, lecturas X/Y y «Calibrar»), `Vials` (dibujo de tubos y burbujas), `PlumbScreen`, `InclineScreen`, `RulerScreen`, `CameraScreen` (horizonte sobre la cámara y permiso; «Horizonte | Metro»), `MetroOverlay` (mira, «Suelo | Techo», alturas del teléfono y del techo, distancia ±, altura del objeto, «＋ Punto» y «＋ Lado»), `AreaScreen` y `AreaParts` (Área por puntos: resultado, dibujo, esquinas y lados), `PlanScreen` (el plano, altura del techo y «PNG / PDF / SVG»), `ArScreen` (Metro AR: mira, distancia, cinta desde la marca, «＋ Punto» y «＋ Lado», aviso de ARCore), `MeasurementsScreen`, `SettingsScreen` y `SettingsParts` (tarjetas, interruptores, Temas) (igual que en las apps hermanas) y `Chrome` (botones redondos, fila superior, selector, fondo topográfico). Solo pintan y avisan. |
| `ui/theme/` | `Theme`: `ThemeMode` (Sistema, Claro, Oscuro azul marino, Negro puro), `Accent` (lima de fábrica, amarillo, naranja, rosa, azul, verde) y `LevelColors`, que todas las pantallas leen. |
| `mcp/` | Herramientas para Arka por IPC firmado (`HubLinkProvider` sobre `familia` › hub, `FAMILIA.md` §3; `McpMode` las responde): `Tokens` (`niv_…`, cifrados con), `LevelTools` (`level_reading`, `level_calibration`, `level_measurements`, `level_distance`, `level_area`, `level_plan`, `level_ar_tape`; solo leen o calculan, a través de la interfaz `LevelData`), `McpHandler` (JSON-RPC, tokens, límites), `McpMode` (estado e interruptores; `LiveReading` y `LiveData` con el sensor y las preferencias) y `HubLinkProvider` (enlace para Gateway Hub con firma; módulo `level_`). |
| `PlanExport.kt` | Pinta el plano en un Canvas (vista previa, PNG y PDF A4) y escribe los tres archivos. |
| `ArMetro.kt` | Metro AR (beta): sesión de ARCore (opcional en el manifiesto, sin permiso de internet) con profundidad si el teléfono la tiene y superficies horizontales y verticales; fondo de cámara en OpenGL y rayo desde la mira en cada fotograma hacia `ArState`. |
| `Platform.kt` | `TiltSensor` (sensor de gravedad o acelerómetro mientras la app está a la vista), `HeadingSensor` (vector de rotación de juego, sin brújula, para «＋ Punto»), `Torch` (linterna con `CameraManager.setTorchMode`) y `Beeper` (pitido de nivelación). |
| `CameraPreview.kt` | Vista previa de la cámara trasera con Camera2 y `TextureView` (sin CameraX); recorte centrado en vertical. |
| `MainActivity.kt` | Crea el estado, conecta el sensor en `onStart`/`onStop`, pantalla encendida, permiso de cámara con cortesía, copiar enlaces e «Ir al Hub». |

Reglas:
- Texto visible en `res/values/strings.xml` (español) y `values-en`.
- Colores siempre de `LevelColors` (nunca fijos en una pantalla, salvo el blanco de la cruz sobre la cámara). Encima del
  acento se usa `LevelColors.OnAccent`; para texto en acento sobre fondos claros, `LevelColors.AccentText`.
- Archivos de pantalla de unas 150 líneas como mucho; si crece, se divide.
- La burbuja va hacia el lado alto: X positivo = derecha, Y positivo = arriba. Nivelado = ambos ejes dentro de ±0,5°.
- `McpTest` usa un `LevelData` falso; `ScreenshotsTest` alimenta gravedad a mano y pone un degradado en lugar de la cámara.

## Ajustes compartidos (módulo `familia/`)
`android/familia` trae los Ajustes que toda la familia copia de Stone: Temas y personalización (`LookPage`: vista previa,
tema, acento con «Mío», tamaño de letra, icono), Pantalla inmersiva, Idioma, Conexión IPC con Gateway Hub, Opiniones y sugerencias (con
«Agitar para reportar» y captura) y «Sobre Nivel». El tema de la app lo envuelve con `FamiliaHost` y le pasa sus colores;
Ajustes pinta `FamiliaSettingsRows` y abre `FamiliaPageScreen`. **No se edita aquí**: el original vive en Inicio
(`laucher-mcp/android/familia`) y se copia con `python3 tools/sync_familia.py`. Sus pruebas corren con
`:app:testDebugUnitTest`.
