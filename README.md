# TejidosAltiplano · Recuperación U2 (versión E)

App Android en **Kotlin Multiplatform** que consume el servicio REST de lotes de producción
del taller TejidosAltiplano. Es el CRUD completo, con manejo de estados y errores y
persistencia local para trabajar sin conexión.

| Módulo | Qué tiene |
|---|---|
| `shared` | Cliente Ktor (expect/actual), DTO, `LotesApi`, Room KMP, repositorio offline-first, Koin |
| `androidApp` | UI en Compose, ViewModels, observador de conectividad |
| `server` | **Servidor de práctica** que imita el servicio del laboratorio (en el examen real ya te lo dan) |

## Cómo correrlo

1. Abre la carpeta en **Android Studio** (JDK 17 o superior). Sincroniza Gradle.
2. Levanta el servidor de práctica en una terminal desde la raíz del proyecto:
   ```bash
   ./gradlew :server:run        # Windows: gradlew.bat :server:run
   ```
   Queda escuchando en `http://localhost:8080`. El emulador lo ve como `http://10.0.2.2:8080`.
   Trae 5 lotes de ejemplo (#91 a #95); #92 y #95 están **EN_TEJIDO** y #93 está **TERMINADO**.
3. Ejecuta la configuración **androidApp** en el emulador.

## Probar en un celular físico

1. El celular y la PC deben estar en la **misma red WiFi**.
2. En la PC, abre PowerShell y ejecuta `ipconfig`. Anota la **Dirección IPv4** del adaptador WiFi (por ejemplo `192.168.1.5`).
3. Levanta el servidor (`gradlew.bat :server:run`). Si Windows pregunta por el Firewall, permite el acceso en **redes privadas**.
4. Instala `TejidosAltiplano.apk` en el celular. Si te lo pide, activa *Instalar apps de origen desconocido*.
5. En la app toca ⚙️ (arriba a la derecha), escribe **solo la IP** (p. ej. `192.168.1.5`) y toca **Guardar**. El puerto 8080 se agrega solo y, si escribes una ruta como `/api/lotes`, se ignora. La app se sincroniza de inmediato.
6. Para volver al emulador: ⚙️ → **Emulador**.

## Cómo probar cada tarea (y las 3 capturas)

| Prueba | Qué hacer |
|---|---|
| Lista con datos 📸 | Abre la app: verás "Cargando…" y luego los lotes |
| Rechazo 400 📸 | Toca **+** y pon cantidad `500`: el mensaje del servicio aparece debajo del campo *Cantidad* |
| 409 al eliminar | Elimina el lote **#92** (EN_TEJIDO): el diálogo explica el motivo y la fila se queda |
| 404 al editar | Abre el lote #94 para editarlo. En otra terminal ejecuta `curl -X DELETE http://localhost:8080/api/lotes/94` y luego toca *Guardar cambios* |
| Modo avión 📸 | Activa el modo avión: la lista sigue con el aviso "Sin conexión" |
| Pendiente | En modo avión registra un lote: aparece como "⏳ Pendiente de envío". Desactiva el modo avión y en unos segundos pasa a "✓ Sincronizado", sin duplicarse |
| Lista vacía | Reinicia el servidor con `./gradlew :server:run --args="--vacio"` y toca ⟳ en la app |
| Error | Detén el servidor y borra los datos de la app (o reinstálala): sale el mensaje de error con **Reintentar** |

Pruebas unitarias: `./gradlew :shared:testDebugUnitTest`

Las capturas de las pruebas en el emulador están en `capturas/`; el detalle de cada una está en `NOTAS.txt`.

## Si la app no se instala ("Error running 'androidApp': Unknown error")

Pasa cuando el emulador queda colgado; el log muestra que el instalador no responde.
Ve a **Device Manager → ⋮ del Pixel 8 → Cold Boot** y vuelve a ejecutar la app.
En **Run → Edit Configurations → androidApp** también conviene marcar
*Always install with package manager*.

## Dónde está cada criterio

- **T1**: `shared/.../data/remote/HttpEngine.kt` (expect) + `androidMain/.../HttpEngine.android.kt` (actual) ·
  `HttpClientFactory.kt` (JSON, `ignoreUnknownKeys`, `ApiConfig.BASE_URL`) · `dto/LoteDtos.kt` (`@SerialName("fecha_corte")`) ·
  `di/SharedModule.kt` (cliente `single`).
- **T2**: `androidApp/.../ui/lista/LotesUiState.kt` (sealed) · `LotesViewModel.kt` (StateFlow) · `LotesScreen.kt`.
- **T3**: `ui/formulario/FormularioViewModel.kt` (`mostrarError`, guard `enviando`) · `FormularioScreen.kt`.
- **T4**: `LotesRepository.actualizar / eliminar` · diálogo de confirmación y avisos en `LotesScreen.kt`.
- **T5**: `data/local/*` (Room) · `LotesRepository.sincronizar / subirPendientes` · `red/ObservadorConectividad.kt`.

## Subir a Git

```bash
git init
git config user.name "Nicolas Pachamora"
git config user.email "tu-correo@ejemplo.com"
git add .
git commit -m "Recuperación U2 versión E: TejidosAltiplano"
git branch -M main
git remote add origin https://github.com/<tu-usuario>/TejidosAltiplano.git
git push -u origin main
```

El `.gitignore` ya excluye `build/`, `.gradle/`, `.idea/` y `local.properties`.
