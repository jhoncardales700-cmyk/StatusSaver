# Generar el APK usando solo un teléfono Android

Este proyecto incluye `.github/workflows/build-apk.yml`. GitHub Actions compila el APK en la nube; no necesitas instalar Android Studio en tu teléfono.

## Pasos
1. Descarga `StatusSaver-Android.zip` y descomprímelo con la app Archivos o ZArchiver.
2. En el navegador del teléfono, entra en https://github.com/ y crea una cuenta o inicia sesión.
3. Pulsa **+** > **New repository**. Nombre: `StatusSaver`. Selecciona **Public** o **Private** y crea el repositorio.
4. En el repositorio, pulsa **Add file** > **Upload files**. Sube el CONTENIDO de la carpeta `StatusSaver` descomprimida (incluida la carpeta oculta `.github`). Si el selector no muestra `.github`, usa la opción de subir el ZIP solo si GitHub lo permite como archivo, o activa mostrar archivos ocultos en tu gestor y sube `.github/workflows/build-apk.yml` mediante **Add file > Create new file** con esa ruta.
5. Pulsa **Commit changes**.
6. Abre la pestaña **Actions** del repositorio. Selecciona **Build Status Saver APK** y pulsa **Run workflow** si no comenzó automáticamente.
7. Espera a que termine en verde. Abre la ejecución completada, baja hasta **Artifacts** y descarga `StatusSaver-debug-apk`.
8. Descomprime el artefacto descargado. Encontrarás `app-debug.apk`. Tócalo para instalarlo y, si Android lo solicita, permite instalar aplicaciones desde ese navegador o gestor de archivos.

## Notas
- La compilación se ejecuta en servidores de GitHub; el APK es de depuración, no una versión firmada para Play Store.
- No compartas contraseñas, claves ni tokens. No hacen falta para esta compilación.
- El artefacto de Actions se conserva 7 días en este flujo; descárgalo antes de que expire.
- La compilación no sustituye las pruebas en un teléfono real. El acceso a `.Statuses` depende del selector de carpetas de Android y del proveedor de archivos.
