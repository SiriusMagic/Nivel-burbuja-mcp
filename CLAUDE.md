# Herramientas (antes «Nivel»): reglas para agentes

- Lee `ARQUITECTURA.md` y abre solo los archivos que necesites.
- Pruebas: `cd android && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` (debe pasar todo).
  Nunca desactives ni saltes una prueba. Lint sin avisos nuevos.
- Cada versión: sube `versionCode` y `versionName`, copia el APK a `android/Herramientas-<versión>.apk` (borra el
  anterior) y anótalo en `CHANGELOG.md`.
- No cambies `applicationId` (`com.zirakusa.nivel`), la firma ni los nombres `level_*` de MCP: así la app se actualiza
  sin desinstalar y Arka no se rompe. Las herramientas nuevas también llevan el prefijo `level_`.
- Matemáticas puras (ángulos, calibración, unidades, formato español, plomada, regla, figuras de Metro AR, cordón,
  calculadora, conversor, cortes, ingletes, foto con escala o perspectiva, formularios, DXF) en `data/`, sin Android y
  con pruebas. Las pantallas solo pintan y avisan. ARCore solo da los puntos.
- Privacidad: ajustes, mediciones, capturas y formularios viven solo en el teléfono (fuera de copias). La cámara solo
  guarda una foto cuando la persona toca «Captura»; las fotos y PDF que se anotan se leen en memoria. Nada sale salvo a
  Arka por IPC firmado (`familia` › hub, `FAMILIA.md` §3) con el interruptor que la persona enciende, o con «Guardar
  como» / «Compartir» que la persona toca; sin permiso de internet, sin anuncios, estadísticas ni cuentas.
- Laboratorio: el motor llega compilado en `android/app/libs/laboratorio.aar`; su código vive en los repositorios privados de
  Sonar, Seismic, Wind y Phys y **no se copia aquí** (este repositorio es público). El micrófono se pide solo al abrir Sonar u
  Osciloscopio y no se graba. Ninguna herramienta MCP enciende micrófono, cámara ni sismógrafo.
- Las herramientas MCP solo leen o calculan. Cada herramienta nueva lleva su prueba en `McpTest`: lista de
  herramientas, llamada correcta, argumentos malos y «no encontrado».
- Prohibido: `eval`, motores de scripts, SQL concatenado. La calculadora y las fórmulas usan el analizador propio
  (`data/Calc.kt`).
- Firma: la de depuración del entorno, igual que el resto de la familia.
- Cada función nueva llega con **su herramienta MCP y su intención en Arka** (o el motivo de no tenerla), y se anota en el mapa: `laucher-mcp/MCP-MAPA.md` (`FAMILIA.md` §13; `python3 tools/mcp_map.py`).
