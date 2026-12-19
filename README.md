# Nivel (nivel de burbuja MCP)

Nivel de burbuja y herramientas de medición para Android, con fondo azul marino de curvas de nivel y acento lima.
Parte de la familia de Stone, Luma, Calculadora, Notas y Filem: tu IA (Claude, ChatGPT…) puede **leer la inclinación
del teléfono, medir y consultar tus mediciones** por MCP.

## Estado (0.10.0)

Barra inferior: **Nivel, Plomada, Ángulo, Regla, Cámara** y Ajustes.

### Nivelar

- **Nivel:** tubo horizontal (X), tubo vertical (Y) y ojo de buey con anillos y cruz; burbujas brillantes que se mueven
  con la gravedad suavizada y se ponen en color de acento dentro de ±0,5°. Lecturas «X: 02,8°» y «Y: 01,5°», botón
  **Calibrar** y linterna.
- **Plomada:** una pesa que siempre cuelga hacia abajo, con un pequeño balanceo, y el desvío grande arriba («-0,9°»).
- **Inclinómetro (Ángulo):** inclinación de la superficie, diana y giro «< -0,9° >»; referencia cara frontal o trasera.
- **Cámara › Horizonte:** horizonte sobre la imagen de la cámara con el ángulo («-9°»); sirve para la pendiente de un
  techo o una rampa. Pide el permiso con explicación.

### Medir

- **Regla:** cm o pulgadas a tamaño real (densidad real de la pantalla), en los dos bordes largos; sirve acostado.
- **Metro (Cámara › Metro):** distancia hasta el pie de un objeto y su altura, sin láser: altura del teléfono e
  inclinación de la cámara, con su margen de error (buena hasta unos 5–8 m). «Suelo | Techo» mide también hasta un
  punto del techo y la altura del techo.
- **Área por puntos (Regla › Área por puntos):** m², perímetro, cada lado y un dibujo a escala, por esquinas (hasta 50),
  o triángulo por lados (Herón). Desde el Metro, «＋ Lado» y «＋ Punto» la llenan sin escribir.
- **Plano (Área por puntos › icono de mapa):** la forma en una hoja A4 con cuadrícula, lados, esquinas, escala y área;
  con la altura del techo, m² de paredes y volumen. Se guarda como PNG, PDF o SVG con «Guardar como» de Android.
- **Metro AR (beta, Cámara › Metro › Metro AR):** con ARCore de Google, distancia del teléfono a cualquier superficie y
  cinta entre dos puntos («Marcar»): recta, horizontal, altura y pendiente. Solo aparece si el teléfono admite ARCore.
  Aún sin probar en teléfonos reales.

### Guardar y ajustar

- **Guardar medición** y **Mediciones guardadas** (en el teléfono), con eliminar: nivel, plomada, inclinómetro, metro y
  área.
- **Ajustes:** Restablecer calibración, Mantener la pantalla encendida, Unidad de pendiente (°, %, mm/m), Sonido de
  nivelación, Temas (Sistema, Claro, Oscuro, Negro y color de acento) y **Conexión IPC con Gateway Hub**.

### Herramientas para Arka (IPC firmado)

Todas solo leen o calculan; ninguna escribe en el teléfono. Mismo canal IPC con Gateway Hub (módulo `level_`) que las
demás apps.

| Herramienta | Qué hace |
|---|---|
| `level_reading` | Inclinación en vivo (X, Y) después de calibrar, con la pendiente. |
| `level_calibration` | El cero puesto con «Calibrar». |
| `level_measurements` | Mediciones guardadas, de la más nueva a la más vieja. |
| `level_distance` | Lo que mide el Metro: distancia, con su ±; también al techo. |
| `level_area` | Área y perímetro por puntos, por lados (a, b, c) o por ancho y largo. |
| `level_plan` | El plano en SVG con área, paredes y volumen. |
| `level_ar_tape` | Lo que mide Metro AR mientras está abierto. |

### Privacidad

Sin anuncios ni estadísticas; sin permiso de internet (solo cámara). Ajustes y mediciones se quedan en el teléfono. La
cámara no guarda imágenes. ARCore es de Google y se rige por su política de privacidad.

APK: [`android/Nivel-0.10.0.apk`](android/Nivel-0.10.0.apk) (`com.zirakusa.nivel`, firmado como Stone y Gateway Hub).

## Compilar y probar

```bash
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

## Siguiente

Ver [`ROADMAP.md`](ROADMAP.md).
