# SwipeData

[Descargar SwipeData 1.7.0 para Android](https://raw.githubusercontent.com/PieroCabaM/SwipeData/v1.7.0/SwipeData.apk)

## Fotos y tamaño de archivo · 1.7.0

El tamaño del archivo actual aparece junto a su nombre en la tarjeta de revisión. La barra inferior sigue mostrando el total marcado en todas las categorías.

Toca la foto, pulsa **Ampliar foto** o desliza hacia abajo para abrir el visor. Usa dos dedos o los botones **+** y **−** para cambiar el aumento entre 1× y 8×. Arrastra para explorar la imagen ampliada. Un doble toque alterna entre el encuadre completo y una vista ampliada. **Ajustar** encuadra toda la foto. **Cerrar** vuelve a la misma tarjeta sin modificar la selección. Deslizar hacia abajo en un video sigue iniciando la reproducción.

El visor pide una versión de más detalle cuando está disponible. El nivel de detalle depende de la resolución original y de la memoria del celular. El porcentaje se refiere al encuadre inicial. Capturas de Android simulado con una imagen de prueba.

<img src="docs/photo.png" width="280" alt="Peso individual y acceso al visor"> <img src="docs/zoom.png" width="280" alt="Visor ampliado al 200 %">

## Indicadores al deslizar · 1.6.0

Los sellos pixelados se vuelven más visibles al deslizar. Al alcanzar el umbral, el teléfono da un toque breve si la respuesta háptica está habilitada. Suelta para marcar a la izquierda (rojo), conservar a la derecha (verde) o reproducir un video hacia abajo (azul). Si vuelves al centro antes de soltar, cancelas el gesto. La eliminación definitiva sigue requiriendo confirmación en **Revisar**.

Ejemplo con un archivo de prueba en Android simulado, a mitad del gesto y al llegar al umbral.

<img src="docs/swipe-partial.png" width="240" alt="Sello de mantener a media intensidad"> <img src="docs/swipe-keep.png" width="240" alt="Sello de mantener al alcanzar el umbral"> <img src="docs/swipe-remove.png" width="240" alt="Sello de eliminar al deslizar a la izquierda">

## Inicio y selección · 1.5.0

Tras buscar los archivos, SwipeData muestra el menú de inicio. **Continuar** recupera la última revisión y **Inicio** vuelve al menú. La primera vez, toca **Empezar**.

- Elige **Fotos**, **Videos**, **Documentos**, **Comprimidos**, **Audio** u **Otros**. El número de cada categoría indica cuántos elementos quedan por revisar. Estos accesos sustituyen el filtro de extensiones de su sección y respetan la preferencia de ocultar stickers.
- Para combinar formatos, pulsa **Filtrar por extensión** y elige la sección. Con todas las extensiones marcadas puedes volver a la galería o al conjunto de archivos completo.
- La barra inferior suma los archivos marcados en todas las categorías y su tamaño al analizarlos. Es una estimación del espacio que podrías liberar. **Deshacer** actualiza el total. En **Revisar** puedes desmarcar elementos, guardar los cambios o confirmar el borrado definitivo. El resultado indica el tamaño de los archivos que se eliminaron correctamente.

Vistas de Android generadas con datos de ejemplo en Robolectric.

<img src="docs/home.png" width="300" alt="Menú con progreso, tipos de archivo y espacio marcado"> <img src="docs/files.png" width="300" alt="Revisión de un archivo ZIP y total por borrar">

## Uso

Aplicación local para Android 11 o posterior. Instala SwipeData.apk y activa el acceso a todos los archivos en Ajustes. No requiere internet. Examina el almacenamiento compartido visible y las tarjetas montadas. Excluye archivos y directorios ocultos, enlaces simbólicos, almacenamiento privado y contenido exclusivamente en la nube.

- Izquierda marca para eliminar. Derecha conserva. Deshacer vuelve al elemento anterior de la sección.
- Abajo abre el visor en fotos y el reproductor en videos. También puedes tocar la barra de reproducción.
- Archivos muestra tamaño y ubicación, la primera página de los PDF compatibles y la extensión de ZIP, RAR y otros archivos. No descomprime paquetes.
- Revisar reúne ambas secciones. Desmarca lo que quieras conservar. La confirmación final borra definitivamente, sin papelera. Si el tamaño o la fecha cambian desde el análisis, se omite el archivo.
- El progreso se guarda en el dispositivo. Al volver se buscan archivos nuevos.

## Compilación

En Linux con JDK 17, zip, Android SDK plataforma 34 y Build Tools 34.0.0, configura ANDROID_HOME, KEYSTORE (ruta a un almacén con una sola clave) y STOREPASS (contraseña del almacén y clave). Ejecuta `bash build.sh`. La clave privada no se incluye. Una firma distinta requiere desinstalar la versión previa.

## Pruebas

Con el mismo SDK y JDK, ejecuta las pruebas locales desde Linux. El sustituto de MimeTypeMap se usa solo en estas pruebas.

```bash
out=$(mktemp -d)
javac -classpath "$ANDROID_HOME/platforms/android-34/android.jar" -d "$out" *.java tests/*.java
for test in FilterTest ResumeTest KindTest SelectionTest
do
  java -ea -cp "$out:$ANDROID_HOME/platforms/android-34/android.jar" "app.desliza.local.$test" || exit 1
done
```

Las pruebas de navegación y gestos de `tests/android/` usan JUnit 4 y Robolectric 4.14.1 con Android 15, recursos de la app y gráficos nativos. No incluyen el sustituto de MimeTypeMap.

## Verificación manual

Usa copias descartables de una foto, un vídeo, un PDF y un ZIP. Comprueba el permiso denegado y concedido, la reproducción, el cambio entre secciones, deshacer, desmarcar y cancelar. Confirma solo la eliminación de una copia y comprueba que se conservan las otras.

## Filtros de la versión 1.1.0

En cada sección pulsa **Filtro**. Para ver solo ciertas extensiones, toca **Ninguna**, marca las deseadas y pulsa **Aplicar**. Para recuperar todas, usa **Todas** cuando la lista esté desmarcada. Las preferencias se guardan por sección. Los recuentos incluyen todos los archivos encontrados antes de filtrar.

**Ocultar stickers de WhatsApp** viene activado en la galería. Identifica las carpetas WhatsApp Stickers y WhatsApp Business Stickers y los archivos WebP cuyo nombre empieza por STK-. Si tus stickers tienen otros nombres y ubicaciones, puedes desmarcar .webp, lo que ocultará también otras imágenes de ese formato.

Cambiar el filtro conserva el progreso y la selección de borrado, incluidos los archivos que quedan ocultos. Comprueba la lista completa en **Revisar** antes de confirmar.

## Interfaz 1.2.0

El tema oscuro combina una barra de título guinda, botones en relieve, iconos de píxeles y un indicador de progreso segmentado. Los nombres y rutas usan fuentes del sistema. La fuente Jersey 10 se incluye con su licencia SIL Open Font License en assets/OFL.txt.

## Vista previa 1.3.0

La galería intenta mostrar imágenes animadas y recurre a fotogramas estáticos o miniaturas de Android si la lectura falla. Para videos prueba también el primer fotograma. Si no hay una vista disponible, pulsa **Reintentar**. Un archivo dañado, cifrado o inaccesible puede seguir sin mostrarse.

**Sticker de WhatsApp** indica una carpeta de stickers reconocida. **Posible sticker de WhatsApp** identifica archivos WebP por el prefijo STK- o por un nombre de 43 caracteres seguido de = en rutas de WhatsApp. Esta estimación puede equivocarse. El filtro de stickers oculta ambas categorías. Desactívalo para revisarlas.

## Continuar la revisión · 1.4.0

Al abrir la app o volver desde segundo plano, se recuperan la sección activa, el elemento actual de cada sección, el historial de decisiones y las marcas pendientes. La galería muestra primero el elemento actual y a continuación las novedades que cumplen los filtros, incluso si tienen una fecha antigua. Si el elemento actual desapareció o terminaste la lista, verás primero las novedades.

La base de datos privada identifica cada archivo por ruta, tamaño y fecha de modificación. Los archivos ausentes durante un análisis pierden su historial. Los que cambian de identidad vuelven a revisarse. Nada se elimina al reanudar. Al terminar, puedes buscar novedades o repetir la revisión visible si no hay marcas pendientes. La sesión de versiones anteriores a 1.4.0 no se puede recuperar.
