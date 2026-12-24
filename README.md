# Status Saver – Guardar Estados

Aplicación Android nativa (Java) para localizar los archivos de estados que WhatsApp ya dejó disponibles en el almacenamiento compartido, guardarlos en la galería, reproducirlos y compartirlos.

## Estado de entrega

- Proyecto Android Studio completo: incluido.
- Código fuente: incluido.
- APK compilado: no incluido. Este entorno no tiene Android SDK ni Gradle instalados, por lo que no es posible compilar ni verificar un APK aquí. El proyecto está preparado para abrirse y compilarse con Android Studio.
- No se incluyen estados, imágenes ni videos de demostración.

## Requisitos

- Android Studio reciente (recomendado Android Studio Ladybug o posterior).
- JDK 17.
- Android SDK Platform 35 y Build Tools compatibles.
- Android 10 (API 29) o posterior en el teléfono.

## Compilar el APK

1. Descomprime `StatusSaver-Android.zip`.
2. Abre Android Studio y selecciona **Open**.
3. Selecciona la carpeta `StatusSaver` (la que contiene `settings.gradle`).
4. Espera a que termine la sincronización de Gradle y acepta la instalación de los componentes del SDK si Android Studio los solicita.
5. Conecta un teléfono Android o usa un emulador y pulsa **Run** para instalar y probar.
6. Para generar un APK: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
7. Android Studio dejará el APK de depuración en `app/build/outputs/apk/debug/app-debug.apk`.

Para una versión firmada para distribución: **Build → Generate Signed Bundle / APK** y sigue el asistente de Android Studio.

## Cómo conectar la carpeta de estados

1. Abre WhatsApp y visualiza los estados que quieres guardar.
2. Abre Status Saver y pulsa **Seleccionar carpeta de estados** (o entra en Ajustes).
3. En el selector del sistema, busca la carpeta `.Statuses` y selecciónala. Una ruta habitual en Android 11 o posterior es:

   `Android/media/com.whatsapp/WhatsApp/Media/.Statuses`

   En algunas instalaciones antiguas la ruta es `WhatsApp/Media/.Statuses`. WhatsApp Business u otras variantes pueden utilizar otra ruta.

4. Si el selector no muestra `.Statuses`, puedes probar seleccionando la carpeta `Media`; Status Saver buscará `.Statuses` dentro de ella. Algunos proveedores de archivos ocultan las carpetas cuyo nombre empieza por punto. Si el proveedor no las expone, Android no permite a esta aplicación acceder a ellas mediante ese selector; no se intenta eludir esa protección.
5. Confirma **Usar esta carpeta**. El permiso de lectura se conserva para próximas sesiones.

Los estados solo se mostrarán si existen en el dispositivo y el proveedor de documentos permite listarlos y leerlos. Normalmente hay que haber abierto el estado en WhatsApp antes. Los estados caducados o eliminados por WhatsApp pueden dejar de estar disponibles.

## Dónde guarda los archivos

- Imágenes: `Pictures/Status Saver/`
- Videos: `Movies/Status Saver/`

El guardado usa `MediaStore` y publica el archivo una vez terminada la copia, de modo que la galería pueda indexarlo. Se conserva el archivo original y su extensión siempre que el proveedor entregue el contenido original.

## Permisos y privacidad

- La app no declara `MANAGE_EXTERNAL_STORAGE` ni solicita acceso general a todos los archivos.
- Usa Android Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`) para leer únicamente el árbol elegido por la persona usuaria.
- Usa `MediaStore` para guardar y administrar los archivos creados por la propia app.
- No lee chats, mensajes, contactos, credenciales ni bases de datos privadas de WhatsApp.
- No envía archivos a servidores.

## Funciones incluidas

- Detección y clasificación de imágenes y videos reales en `.Statuses`.
- Actualización manual de la lista.
- Miniaturas de imágenes y fotogramas de video cuando Android puede generarlos.
- Visor de imágenes y reproductor de video.
- Guardado en `Pictures/Status Saver` y `Movies/Status Saver`.
- Compartir archivos con otras aplicaciones usando URI y permiso temporal de lectura.
- Biblioteca de guardados, eliminación confirmada y ajustes.
- Acceso persistente a la carpeta autorizada.
- Icono adaptativo personalizado y navegación inferior.

## Limitaciones conocidas

- Android 10 o posterior es requisito de esta versión.
- La estructura interna de almacenamiento de WhatsApp puede cambiar.
- La visibilidad de `.Statuses` depende del selector de documentos y del proveedor de archivos instalado en el dispositivo. Si este oculta la carpeta, la app no puede forzar su aparición.
- El botón de calificación abre la ficha de Google Play del identificador de paquete `com.statussaver.app`; esa ficha solo existirá cuando la app se publique con ese mismo identificador.
- Antes de publicar en Play Store se deben completar pruebas en dispositivos reales, firma de producción, ficha de privacidad y los requisitos de publicación vigentes.

## Identificador

- Application ID: `com.statussaver.app`
- Versión: `1.0.0`
- `minSdk`: 29
- `targetSdk`: 35
