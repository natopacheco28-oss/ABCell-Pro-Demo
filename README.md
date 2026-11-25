# ABCell Pro Demo — prueba completa de 7 días

Demo del sistema de gestión de taller **ABCell Pro**: **todas las funciones de la
aplicación** (órdenes, pagos, inventario, catálogo, ubicaciones, reportes,
tickets, impresión, WhatsApp, utilidades Android y modo maestro), **sin límites
de uso**, pero con una **prueba de 7 días naturales** por PC.

## Cómo funciona la prueba

- La prueba **comienza la primera vez que abres el programa** en el perfil de
  usuario de esa PC. Descargar, copiar o descomprimir el ZIP no inicia el plazo.
- Dura **7 días naturales (168 horas)** y transcurre aunque el programa esté
  cerrado. Mientras está abierto se revisa cada 30 segundos.
- **Al vencer, el programa no se puede volver a ejecutar**: al abrirlo muestra
  un aviso y se cierra. Los datos guardados no se borran. Para usarlo después de
  los 7 días hay que entregar la **versión completa** al comprador.
- El registro de la prueba vive **fuera del ZIP**, en el perfil de usuario:
  - Windows: `%LOCALAPPDATA%\ABCellPro7Dias\trial.json`, con respaldo en
    `HKEY_CURRENT_USER\Software\ABCell\ABCellPro7Dias` (valor `TrialState`).
  - Linux (desarrollo): `~/.local/share/ABCellPro7Dias/trial.json`.
- Volver a descomprimir o mover el ejecutable **no reinicia la prueba** en el
  mismo perfil. Borrar los registros, cambiar de perfil de usuario o modificar
  el reloj pueden eludir un control local: es una disuasión básica, **no un DRM
  inviolable**.
- Si se detecta un atraso considerable del reloj, se pide corregir la fecha y
  hora. Se toleran ajustes pequeños (5 minutos).

## Datos en blanco

La demo **no incluye ningún dato del taller del autor** (nombre, teléfono,
dirección, logo). Al primer uso todo viene en blanco y el que pruebe la demo
ingresa sus datos desde **Configuración de taller**. La base de datos se crea
vacía (sin órdenes, sin inventario del taller); el catálogo base de servicios y
ubicaciones es genérico de la aplicación, no datos de un negocio real.

## Ejecutar desde el código

Recomendado: Python 3.12.

**Windows:**

```powershell
python -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt
.venv\Scripts\python main.py
```

**Linux (desarrollo):**

```bash
python3 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
.venv/bin/python main.py
```

En Linux, Qt requiere las bibliotecas gráficas del sistema (p. ej. en Debian/Ubuntu:
`sudo apt-get install libgl1 libegl1 libxkbcommon0 libdbus-1-3`). Para pruebas sin
pantalla: `QT_QPA_PLATFORM=offscreen .venv/bin/python -m unittest discover -s tests -v`.

## Compilar el ejecutable Windows

**El `.exe` Windows se compila en Windows** (no es compilación cruzada). Desde
PowerShell en la carpeta del código:

```powershell
.\build_demo_windows.ps1
```

Crea el entorno, corre las pruebas, descarga ADB platform-tools si no lo hay y
empaca con PyInstaller. Resultado: `dist\ABCell Pro Demo.exe`. Usa
`.\build_demo_windows.ps1 -SkipAdbDownload` si tienes ADB instalado localmente.

También puedes compilar desde **GitHub Actions**: el workflow **Compilar ABCell
Pro Demo** (`workflow_dispatch`, se ejecuta manualmente) compila en un runner
Windows y publica el artefacto **ABCell-Pro-Demo-Windows**.

Al entregar la prueba a un negocio, usa el `.exe`, no el ZIP de código fuente.

## Pruebas

```bash
python -m compileall -q config core database integrations services ui tests main.py trial.py
python -m unittest discover -s tests -v
```

Las pruebas de la prueba de 7 días (vencimiento, integridad, reloj, almacenamiento
y fail-closed) usan directorios y registros en memoria temporal, nunca tocan el
perfil real ni la base de datos de la demo.

## Estructura

| Archivo / carpeta | Responsabilidad |
|---|---|
| `main.py` | Arranque, carpeta de datos portable y verificación de la prueba de 7 días |
| `trial.py` | Registro y control de la prueba de 7 días (reloj, integridad, bloqueo) |
| `config/` | Configuración del taller (por defecto en blanco) e identidad |
| `core/`, `database/`, `services/` | Catálogo, base SQLite y lógica de negocio |
| `integrations/` | Tickets, impresión, WhatsApp y utilidades ADB |
| `ui/` | Ventanas, estilos y controles |
| `tests/` | Pruebas de la prueba de 7 días y de negocio |
| `build_demo_windows.ps1` | Compilación del `.exe` del demo en Windows |

## Avisos

La firma de autor visible es **ABCell Profecional**. Es un crédito de autoría,
**no una firma digital Authenticode**: no elimina los avisos de SmartScreen ni
acredita un editor verificado. Este proyecto no incluye certificado ni afirma
que sus ejecutables estén firmados digitalmente.
