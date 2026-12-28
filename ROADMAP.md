# Hoja de ruta

Hecho hasta 1.3.0: ver [`README.md`](README.md) y [`CHANGELOG.md`](CHANGELOG.md). Todo lo de abajo está pendiente.
Cada función nueva llega con su herramienta MCP y su intención en Arka (o el motivo de no tenerla).

## Siguiente: probar en teléfono y Metro AR fuera de beta
- Comprobar en un teléfono real la conexión con Arka tras actualizar a 1.2.0 (debe quedar apagada y explicarlo).
- Probar Doblado EMT con un tubo de verdad: calibrar, doblar un 90°, un desvío y una silla, y comparar las marcas con la
  cinta; también compartir la hoja en PDF.
- Comprobar con la ficha del fabricante o la norma los valores típicos sin verificar (lista en `CHANGELOG.md`, 1.1.0).
- Probar Metro AR en teléfonos reales (los nueve modos, arrastrar puntos, linterna y Captura): en 1.0.0 solo está
  probada su matemática y su pantalla con ARCore simulado.
- Quitar «beta» solo cuando las medidas coincidan con una cinta métrica.
- Anotar en `laucher-mcp/MCP-MAPA.md` las 9 herramientas nuevas de 1.0.0 y las 6 de 1.1.0, con sus frases en Arka (ese mapa vive en otro repositorio, que no
  estaba disponible al hacer esta versión).

## Laboratorio, después de probarlo
- Probar en teléfonos reales las seis herramientas: el sonar contra una pared medida con cinta, el sismógrafo una noche entera
  (batería), un motor conocido y un video de caída libre.
- Retirar de la Tienda las cuatro apps sueltas solo cuando los probadores confirmen que aquí hacen lo mismo.

## 1.4.0: precisión
- Calibración en dos pasos (girando el teléfono 180°) para anular el error del sensor y de la carcasa.
- Bloquear la lectura («Retener») y medir con el teléfono de canto en el ojo de buey.
- Vista previa de la cámara en horizontal sin recorte y con el giro del sensor de la cámara.

## 1.5.0: mediciones
- Nombre o nota en cada medición, compartir y exportar a CSV.
- Herramienta MCP para que la IA pida guardar una medición (con permiso de escritura; hoy todas solo leen o calculan).

## Después
- Aviso de «superficie equivocada» en Metro AR: la especificación solo nombra esta categoría y su consejo («mirar al
  suelo»), sin una regla calculable (qué superficie es la equivocada ni con qué umbral); sin esa regla no se añade.
- Lienzo libre del Plano (A6: líneas, arcos, desplazamiento paralelo, cotas editables, escala por dos puntos e importar
  DXF): el Plano de hoy se construye por esquinas; un lienzo con selección, arrastre, restricciones y un lector de DXF
  es un editor aparte con su propio modelo de datos, y hacerlo a medias dejaría dibujos que no se pueden corregir.
- Ranuras en Cortes de tablero (A4): la especificación solo nombra «ranuras con ancho y alto» sin decir cómo se cortan
  ni dónde van; sin esa regla no se puede calcular bien.
- Buscar texto en un PDF (A7): `PdfRenderer` solo entrega el texto de una página desde Android 15; para los teléfonos
  anteriores haría falta una librería de PDF, y esta versión no añade librerías.
- Visor 3D de lo medido (A8): necesita un motor 3D; no cabe bien en esta versión sin librerías grandes.
- Medir en vídeo (A10): grabar y anotar vídeo pide otro flujo de cámara y mucho almacenamiento; se deja para después.
- Escáner de QR y documentos (A11): las librerías habituales (ML Kit) dependen de Servicios de Google Play; buscar una
  opción sin esa dependencia.
- Etiquetas para imprimir (A15): necesita impresoras concretas; se deja para después.
- Dictado de medidas (A9): no se hace aquí porque la app Notas de la familia ya lo cubre.
- Dispositivos Bluetooth de otra marca (toda la columna B: medidores láser, niveles y sensores): no se implementan en
  esta versión; necesitarían permisos de Bluetooth y los protocolos de cada aparato.
- Fuera del pedido de 1.1.0: LiDAR (casi ningún Android lo trae), nube (pide cuenta y servidor, y la app no tiene internet)
  y gafas o visión artificial (piden aparatos o modelos propios).
- Transportador con la cámara (ángulo entre dos líneas).
- Widget con la última medición.
