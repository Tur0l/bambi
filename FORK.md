# Bambi Táctil

Fork de **[Bambi](https://github.com/grodri99/bambi)** (de grodri99) que añade un **modo táctil** para usarlo en el
móvil, en horizontal. Es el mismo APK para el móvil y para la tele: el modo táctil se activa solo en aparatos con
pantalla táctil que no son una tele. En una tele o caja Android TV la app se comporta exactamente como el original.

## Qué cambia respecto al original

**Solo en el móvil (modo táctil):**

- Pantalla completa, con la interfaz a la escala de una tele 1080p (540 dp de alto), para que todas las pantallas
  quepan en horizontal sin rediseñarlas. Se respeta el hueco de la cámara.
- Gesto de atrás del sistema en todas las pantallas (antes solo llegaba al elemento con el foco del mando y, sin
  foco, cerraba la app).
- Inicio: los destacados de la portada se pasan deslizando a los lados. Al volver de una ficha la página sigue donde
  estaba, y Atrás sube al principio antes de preguntar si se sale.
- Catálogo infinito: la fila pide más títulos al deslizar hasta el final (en la tele lo hace el foco del mando).
- Puntuar en Trakt (al acabar en el reproductor y en la ficha): se elige tocando o deslizando por las estrellas y no se
  guarda nada hasta pulsar «Guardar».
- «Sincronizar subtítulos» con botones: −1 s, −50 ms, Auto, +50 ms, +1 s y cerrar.
- Ajustes y Fuentes: tocar una sección o un buscador del menú de la izquierda lo abre (en la tele basta con pasar por
  encima), y la explicación de un ajuste sale al tocarlo. Los paneles laterales se cierran tocando fuera.
- Ficha: «Más episodios» y «Similares» bajan la página hasta su sitio.
- Tu año en Bambi: se pasa tocando a los lados y se pausa en el centro.
- Diálogos (PIN, actualización, categorías) a la misma escala que el resto, para que quepan enteros.
- Filas de Inicio (Ajustes) y retardo del audio (reproductor) con botones: en la tele van con ◀ ▶.
- Avanzar con el dedo hasta el final se queda 5 s antes, como con el mando: no da el vídeo por visto sin querer.
- Bloqueo infantil en el reproductor (candado arriba a la derecha; se quita manteniéndolo pulsado). También vale para los
  botones de unos auriculares Bluetooth.
- Asistente: el teclado sale al tocar los campos de clave, y «Todo listo» se puede deslizar hasta «Empezar a ver».
- Reproductor: toque = controles; doble toque a los lados = ±10 s, en el centro = pausa; arrastrar en horizontal
  para buscar; barra de progreso táctil; brillo (mitad izquierda) y volumen (mitad derecha) deslizando en vertical;
  pellizco para quitar o poner las bandas negras; botones de volver, ±10 s, pausa y audio/subtítulos; las píldoras de
  «Siguiente episodio» y «Saltar intro» se tocan.
- Audio 5.1/7.1 mezclado a estéreo dentro de la app, con el canal central (diálogos) en los dos lados. Algunos
  móviles (visto en un POCO F8 Ultra) aceptan PCM 5.1 por una salida directa y solo sacan los canales delanteros: se
  oían la música y los efectos, pero no los diálogos.

**En todos los aparatos:**

- Se instala como **Bambi Táctil** (`com.shieldstream.tv.tactil`), al lado del Bambi original si se quiere.
- Las actualizaciones automáticas salen de las Releases de este fork.

## Instalar

- **Móvil:** descarga `Bambi.apk` de la [última versión](https://github.com/Tur0l/bambi/releases/latest) y ábrelo.
- **Android TV / Shield:** en la app *Downloader*, escribe el código **`1081835`** (lleva siempre a la última versión:
  `https://github.com/Tur0l/bambi/releases/latest/download/Bambi.apk`).
- Después se actualiza sola: *Ajustes → Buscar actualizaciones*.

## Versiones

`1.0.12.1` = la 1.0.12 de grodri99 + la revisión 1 del fork. Al traer una versión nueva del original se pasa a
`1.0.13.1`… El `versionCode` es el de upstream ×100 + la revisión (`11201`), así siempre sube.

## Mantenimiento

- `main` = el original + los cambios del fork. Los cambios del fork van en ficheros propios siempre que se puede
  (`ui/touch/TouchUi.kt`, `PlayerTouch.kt`, `PlayerTouchCards.kt`, `PlayerLock.kt`, `StereoDownmix.kt`, `TouchWindow.kt`) o marcados con «Fork táctil» en un
  comentario, para que traer el original dé pocos conflictos:

  ```bash
  git fetch upstream
  git merge upstream/main
  ```

  Que no haya conflictos no quiere decir que encaje: en la 1.0.9 la fusión dejó dos `setAudioProcessors` seguidos y
  anulaba el realce de voces. Mirar también a mano lo que upstream haya tocado en el reproductor y en el audio, y lo
  nuevo que solo responda a teclas o al foco (con el dedo ningún elemento coge el foco). Un `Dialog` es otra ventana y
  pierde la escala: envolver su contenido en `TouchDialogScale`. Pruebas del fork:
  `StereoDownmixTest`, `PlayerTouchCardsTest`, `PlayerTouchSessionTest`, `TouchRatingDialogTest`, `TouchRowsTest`, `TouchOptionRowTest`,
  `TouchHomeRowsTest`, `TouchSettingsPanesTest` y `TouchSourcesPanelTest`.

- Compilar la versión publicable: la clave de firma **no está en el repo**; su ruta y contraseñas van en
  `local.properties` (`releaseStoreFile`, `releaseStorePassword`, `releaseKeyAlias`, `releaseKeyPassword`), y un
  fichero `.public_build` con `1` garantiza que no se cuela ninguna clave personal en el APK:

  ```bash
  bash ./gradlew test :app:assembleRelease
  ```

  El APK se publica en la Release como **`Bambi.apk`** (es el nombre que busca el actualizador).

La licencia es la del original: GPL-3.0.
