# PC Remote — Apaga / suspende tu PC desde el celular

## 1. Obtener el APK (GitHub Actions)
1. Crea un repo en GitHub (puede ser privado) y sube el contenido de esta carpeta.
2. Pestaña **Actions** → workflow **Build APK** se ejecuta solo (≈3 min).
3. Abre la ejecución → sección **Artifacts** → descarga `PCRemote-apk` (zip con `app-debug.apk`).
4. Pásalo al celular e instálalo (permite "instalar apps desconocidas").

Alternativa: abrir la carpeta en Android Studio → Build → Build APK(s).

## 2. Instalar el agente en el PC (Windows)
1. Copia la carpeta `pc-agent` al PC.
2. Clic derecho en `instalar.bat` → **Ejecutar como administrador**.
3. Anota la **clave**, la **IP** y (opcional) la **MAC** que muestra.

El agente arranca solo en cada inicio de sesión. Para quitarlo: `desinstalar.bat`.

## 3. Configurar la app
⚙ → IP, puerto 8765, clave, MAC (opcional) → **Guardar y probar**. Debe salir "● PC en línea".

## Notas
- Celular y PC deben estar en la misma red WiFi/LAN. La red del PC debe estar marcada como **Privada** en Windows.
- Conviene reservar la IP del PC en el router (DHCP estático) para que no cambie.
- Si "Suspender" hiberna en vez de suspender: `powercfg -h off` (como admin).
- Wake-on-LAN requiere activarlo en la BIOS y en la tarjeta de red (propiedades del adaptador → Energía / Opciones avanzadas). Funciona mejor por cable.
- Mantener presionado Apagar/Reiniciar ejecuta sin confirmación.
