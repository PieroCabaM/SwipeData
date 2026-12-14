# SwipeData

[Descargar APK para Android](https://github.com/PieroCabaM/SwipeData/releases/latest/download/SwipeData.apk)

Aplicación local para Android 11 o posterior. Instala SwipeData.apk y activa el acceso a todos los archivos en Ajustes. No requiere internet. Examina el almacenamiento compartido visible y las tarjetas montadas. Excluye archivos y directorios ocultos, enlaces simbólicos, almacenamiento privado y contenido exclusivamente en la nube.

- Izquierda marca para eliminar. Derecha conserva. Deshacer vuelve al elemento anterior de la sección.
- Abajo sobre un video abre el reproductor. También puedes tocar la barra de reproducción.
- Archivos muestra tamaño y ubicación, la primera página de los PDF compatibles y la extensión de ZIP, RAR y otros archivos. No descomprime paquetes.
- Revisar reúne ambas secciones. Desmarca lo que quieras conservar. La confirmación final borra definitivamente, sin papelera. Si el tamaño o la fecha cambian desde el análisis, se omite el archivo.
- El progreso se mantiene durante la sesión. Al reiniciar se vuelve a analizar el almacenamiento.

## Compilación

En Linux con JDK 17, zip, Android SDK plataforma 34 y Build Tools 34.0.0, configura ANDROID_HOME, KEYSTORE (ruta a un almacén con una sola clave) y STOREPASS (contraseña del almacén y clave). Ejecuta `bash build.sh`. La clave privada no se incluye. Una firma distinta requiere desinstalar la versión previa.

## Verificación manual

Usa copias descartables de una foto, un vídeo, un PDF y un ZIP. Comprueba el permiso denegado y concedido, la reproducción, el cambio entre secciones, deshacer, desmarcar y cancelar. Confirma solo la eliminación de una copia y comprueba que se conservan las otras.
