# Handoff — 2026-11-24 (v0.4.0 — Android 17/API 37, toolchain AGP 9/Gradle 9.6, edge-to-edge, firma de subida + AAB; preparada para Play)

Proyecto: `pruebas-omp/primer_test` = **app Android "Where's my car!"** (`com.juanca.wheremycar`).
Idioma del usuario: **español** — todas las respuestas en español.
Versión actual: **0.4.0 (versionCode 10)** — código completo, `lintDebug` + `assembleDebug` +
`assembleRelease` + `bundleRelease` ✅ (AAB firmado con la upload key, verificado con bundletool)
e **INSTALADA y verificada en el BL8800 Pro el 2026-11-25** (datos restaurados tras el
`INSTALL_FAILED_UPDATE_INCOMPATIBLE` esperado por keystore debug nuevo; ver «Verificación de
v0.4.0»). Edge-to-edge (API 35+) **verificado el 2026-11-25 en el emulador API 35** (KVM ya
habilitado: `jacse` añadió `juanca` al grupo; lanzar con `sg kvm`) — el AVD `api37` está ROTO
(imagen 37 en crash-loop de surfaceflinger, usar `api35`). Todo lo de versiones anteriores
sigue verificado: tandas
GPS con desconexión real (v0.3.3), fotos por coche (v0.3.6), bola verde + reordenado **verificado
en vivo por el usuario (2026-11-24)**. Causa raíz histórica del «Sin posición»: permiso de
ubicación en segundo plano denegado por el sistema.

## ⭐ Especificación de flujos (acordada 2026-11-10, ampliada 2026-11-15 — NO cambiar sin pedir)

1. **Añadir radio**: «Añadir radio» abre la lista de dispositivos emparejados
   (`BluetoothAdapter.bondedDevices`, SIN escáner — decisión explícita). Tocar uno → diálogo
   «Nombre de la radio» (nombre editable por defecto) → «Añadir».
2. **Eliminar radio**: long-press → diálogo de confirmación → borra radio + sus ubicaciones.
3. **Ver ubicaciones**: tap simple en la tarjeta → `LocationsActivity` (de más reciente a más
   antigua; la primera = dónde aparcaste).
4. **Abrir Google Maps**: tap en cualquier entrada → Maps **externo** (nativo vía `setPackage`
   o web) con marcador; el usuario decide si navega.
5. **Ayuda**: `HelpActivity` (`help_text`) incluye ahora la sección «CÓMO REGISTRA LA APP CON LA
   APP CERRADA» + ejemplo 5.
6. **NUEVO v0.3.0 — registro con la app cerrada**: servicio en primer plano permanente mientras
   quede ≥1 radio marcada (notificación fija canal `watch`); al desconectarse una radio marcada
   se guarda SU ubicación (GPS forzado si hace falta) y suena la notificación «Ubicación del
   coche guardada» cuyo **tap abre Google Maps directamente** (sin coords → `LocationsActivity`).
7. **NUEVO v0.3.0 — batería**: primer arranque → diálogo (una sola vez, prefs) con acceso
   directo a «Ajustes → Batería» para eximir la app del killer de Blackview.
8. **NUEVO v0.3.1 — reconciliación on-launch**: si la radio se desconecta con la app muerta a la
   fuerza (deslizar en recientes → force-stop → receiver deshabilitado), al reabrir la app suena
   la notificación de siempre con texto «se desconectó con la app cerrada» y se guarda un evento
   APROXIMADO (`recovered=1`: hora de la última conexión confirmada, sin posición). Detalle y
   justificación en «Arquitectura de reconciliación» más abajo y en `help_text`.

## Arquitectura de registro (v0.3.0) — ficheros nuevos en `bluetooth/` + `ParkingNotifications.kt`

- **`ParkingWatchService`** (foreground, `foregroundServiceType="connectedDevice"`, `START_STICKY`):
  - `companion { @Volatile running; ensureService(context) }` — único punto de arranque
    (`ContextCompat.startForegroundService`). Lo llaman: `MainActivity.onCreate`,
    `BootReceiver` (BOOT_COMPLETED + MY_PACKAGE_REPLACED) y `FallbackReceiver` (red de seguridad).
  - `onStartCommand`: `startForeground` **síncrono** (regla de 5 s) con `watchNotification`
    (canal `watch`, `IMPORTANCE_LOW`, `setOngoing`, `setShowBadge(false)`); tipo
    `CONNECTED_DEVICE` en SDK≥34, `0` en API 30 (el nuestro). Luego auto-stop SOLO si
    `markedRadioDao().count()==0` (con 0 radios la notificación desaparece sola).
  - `onCreate`: registra dinámicamente `ACTION_ACL_CONNECTED` + `ACTION_ACL_DISCONNECTED`
    (`ContextCompat.registerReceiver`, `RECEIVER_EXPORTED` — el broadcast viene de
    `com.android.bluetooth`, otro uid) y hace `checkInitialConnection()` con
    `getProfileProxy` A2DP+HEADSET (el estado de conexión se pierde al renacer el proceso).
  - `onDisconnected` → `ParkingRecorder.recordIfMarked` → repinta la fija con
    `watch_text_saved`. KDoc: ver comentario sobre warning FGS de background start (inofensivo,
    el arranque real es desde activity o receiver de sistema).
- **`ParkingRecorder`** (lógica común): `recordIfMarked` → si la dirección es radio marcada →
  `bestLocation` → inserta `DisconnectionEvent` → `ParkingNotifications.showSaved`.
  **Política GPS**: acepta `lastLocation` si `elapsedRealtime` la marca <10 min; si no,
  `getCurrentLocation(PRIORITY_HIGH_ACCURACY)` con `withTimeout(20s)`; si falla/nada → la vieja
  `last` antes que NULL. Esto elimina en la práctica los eventos con coordenadas NULL (el mal de
  0.2.0 con el móvil en casa). `CancellationException` se re-lanza siempre.
- **`FallbackReceiver`** (manifest, `ACTION_ACL_DISCONNECTED`, `exported=true`): SIEMPRE hace
  `ensureService` primero; si `ParkingWatchService.running` sale enseguida (desduplicado — mismo
  proceso estático compartido); si no, `goAsync()` + coroutine IO hasta terminar el guardado
  (arregla el fire-and-forget del receiver viejo, que perdía el guardado si el proceso moría
  a mitad).
- **`BootReceiver`** (BOOT_COMPLETED + MY_PACKAGE_REPLACED, `exported=true`): solo `ensureService`
  (arranque exento de las restricciones de FGS-background). SIN `LOCKED_BOOT_COMPLETED` (no hay
  direct-boot).
- **`ParkingNotifications`**: canales `watch` (LOW, fija) y `result` (DEFAULT + sonido,
  `notify(id = event.id)`, `setAutoCancel`). `showSaved`: con coords → tap =
  `LocationMaps.pendingIntent` (geo:/web, `FLAG_IMMUTABLE|UPDATE_CURRENT`, NEW_TASK); sin coords
  → `LocationsActivity` (EXTRA_ADDRESS/EXTRA_NAME) que ya explica «sin posición». La fija usa
  id 1 (`NOTIF_WATCH`) y `contentIntent` → MainActivity.
- **`LocationMaps`**: refactor con `targetIntent` privado + `open()` (igual que antes) +
  `pendingIntent(context, requestCode, lat, lng)` para las notificaciones.
- **ELIMINADO `DisconnectionReceiver.kt`** (y su entrada de manifest) — lo sustituye el par
  servicio + `FallbackReceiver`. El receiver del manifest que queda (`FallbackReceiver`) sigue
  **`exported="true"` (CRÍTICO: Android 11+ rechaza broadcasts de otro uid a componentes no
  exportados; verificado con `aapt dump xmltree` en 0.2.0). NO cambiarlo a false.
- **`MainActivity`**: `onCreate` → `checkPermissions(); ParkingWatchService.ensureService(this);
  maybeShowBatteryDialog()`. `POST_NOTIFICATIONS` añadido a `REQUIRED_PERMISSIONS` en SDK≥33
  (en API 30 no aplica). Diálogo batería una sola vez: prefs `wheremycar_prefs` /
  `battery_prompted`; abre `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` (NO se usa el
  permission `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, que Play castiga).
- **Manifest** añade: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`,
  `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `<service .bluetooth.ParkingWatchService
  exported=false foregroundServiceType=connectedDevice>`, receivers `FallbackReceiver` y
  `BootReceiver`. `MarkedRadioDao.count()` (nuevo) para el auto-stop.
- **Decisiones**: WorkManager NO (latencia); bindService a profile proxy NO (innecesario con
  FGS + exención); la fija está siempre visible con ≥1 radio (consentimiento visible,
  Play-justificable); diálogos de string revisados: `%1$s` solo donde hay formato.

## Arquitectura de reconciliación (v0.3.1) — fichero nuevo `bluetooth/ConnectionMarks.kt`

**Bug (TODO §4, auditoría 2026-11-15 21:41)**: deslizar la app de recientes en Blackview hace
`am force-stop` → proceso muerto Y flag `stopped` (recalls deshabilitados) → la desconexión del
Coche Pequeño de las 21:24:28 NO se guardó. Ninguna pieza de manifest sobrevive a eso: la única
recuperación posible es **al reabrir la app**.

- **`ConnectionMarks`** (`object`, prefs `MainActivity.PREFS` — compartidas, ahora `const val`):
  clave `watch_connected_<MAC>` → `Long` = hora de la última conexión CONFIRMADA. Escrituras:
  `ParkingWatchService` (`onConnected`, `checkInitialConnection`/`setConnectedFrom`) marca;
  `onDisconnected` tras `recordIfMarked` borra; `MainViewModel.removeRadio` borra. Sobreviven al
  force-stop (prefs en disco); `FallbackReceiver` no las toca (el servicio vivo es quien marca).
- **`MainViewModel.recoverLostDisconnections(connected: List<String>?)`** (suspensión, IO),
  llamado desde `MainActivity.onStart` tras la snapshot: por cada marca huérfana (dirección NO en
  la foto actual de Bluetooth):
  1. foto `null` (no fiable) → NO inventar nada (return inmediato).
  2. radio ya no existe → solo consumir la marca huérfana.
  3. `DisconnectionEventDao.hasEventSince(address, markedSince)` > 0 → el servicio/receiver SÍ
     llegó a registrar → consumir sin duplicar.
  4. si no → `ParkingRecorder.recordRecovered` (evento `recovered=1`, ts = `markedSince`, coords
     NULL **deliberado**: el teléfono viajó con el coche, un GPS tardío mentiría) + notificación
     `result` con `saved_text_recovered`. La marca se consume SIEMPRE (idempotencia).
- **`ConnectionStatus.connectedAddressesOrNull`** (renombrado): ahora `null` si **cualquiera** de
  los perfiles A2DP/HEADSET no responde en 2 s (antes `all`), sin permiso o BT apagado — una
  radio conectada podría esconderse en el perfil mudo. Lista (aunque vacía) = fiable → se
  reconcilia. La misma llamada alimenta `onConnectedSnapshot` (`orEmpty()`).
- **BD v2**: columna `recovered INTEGER NOT NULL DEFAULT 0` (`MIGRATION_1_2`, ALTER TABLE
  conservando datos; `@ColumnInfo(defaultValue = "0")`). UI: `LocationsAdapter` muestra
  `location_recovered` en lugar de coords; `LocationsActivity` al tocar explica con
  `recovered_explained`; notificación con texto propio (tap sin coords → `LocationsActivity`,
  rama ya existente). `help_text` documenta el aviso de recuperación.
- **Descartado**: WorkManager/AlarmManager (force-stop los cancela igual); `QUERY_ALL_PACKAGES`
  para detectar el flag `stopped` vía PackageManager (sobrepermiso). Nota: la marca NO borra
  cuando la radio sigue conectada en la reconciliación (`continue`) — la gestiona el servicio.

## Arquitectura v0.3.2 (2026-11-22) — GPS propio, fuera de recientes y botón «Comprobar»

**Diagnóstico previo (desconexiones 18→21-11 con `recovered=0` y coords NULL)**: el servicio
estaba vivo y el sistema sabía posicionarse (`dumpsys location` daba fixes recientes), pero la
petición concreta fallaba: `appops` marca `COARSE_LOCATION: foreground` (Blackview degrada el
permiso a «solo en primer plano») y `FINE_LOCATION: rejectTime=+23m`; el one-shot *fused* de
Play Services sin wakelock con pantalla apagada no recibía ninguna lectura (el CPU se suspende)
y el código viejo era **mudo** (ningún log). El fused one-shot queda descartado.

- **`location/CurrentLocationProvider.kt`** (NUEVO; `ParkingRecorder.bestLocation` pasa a ser
  un puente `suspendCancellableCoroutine` sobre `request(callback)`, firmas intactas):
  listener en TODOS los proveedores encendidos (`getProviders(true)`); solo acepta lecturas
  NUEVAS (`location.elapsedRealtimeNanos / 1_000_000 >= startedAt` — ⚠️ `Location` no tiene
  `elapsedRealtime`, la unidad es NANOS mientras `SystemClock.elapsedRealtime()` va en ms: no
  fiarse); wake-lock `PARTIAL_WAKE_LOCK` `wheremycar:location` (`setReferenceCounted(false)`,
  tope `TIMEOUT_MS + 5000`) para CPU con pantalla apagada; early-exit con precisión ≤
  `GOOD_ACCURACY_M` (25 m); timeout 20 s; red de seguridad `getLastKnownLocation` de todos los
  proveedores < `LAST_KNOWN_MAX_AGE_MS` (30 min, la del trayecto en coche). `request` devuelve
  false y entrega `callback(null)` de inmediato si no hay permiso o proveedores apagados
  (no se queda colgado esperando). Logs SIEMPRE con tag `LocationProvider` (cada camino: sin
  permiso / proveedores apagados / sin lectura nueva + edad de la última conocida / posición
  obtenida con coords + hAcc + proveedor) — así se diagnosticará si vuelve a fallar.
  `hasLocationPermission()` es de INSTANCIA (FINE o COARSE concedidos). Manifiesto: +
  `WAKE_LOCK`, + `ACCESS_COARSE_LOCATION` explícita (degradación del fabricante).
- **Play Services FUERA del `build.gradle`**: `play-services-location` y
  `kotlinx-coroutines-play-services` estaban huérfanos (`ConnectionStatus` usa
  `CompletableDeferred`, no el `Task.await()` de GMS). APK sin R8 sube a ~24 MB (debug, da
  igual); `assembleDebug` ✅ sin ninguna dependencia GMS.
- **Fuera de recientes a propósito**: `android:excludeFromRecents="true"` en `.MainActivity`
  (deslizar en el launcher Blackview = `force-stop` con flag `stopped` → receiver deshabilitado;
  ver bug de v0.3.1). El servicio en primer plano es componente independiente y NO se ve
  afectado; el icono relanza la activity. Descartado `noHistory` (mataría la UI en cada HOME) y
  `singleTask` (no evita el deslizado). `help_text` reescrito: el aviso «NO deslices…» se
  sustituye por la explicación de que la app NO aparece en recientes a propósito; + bala de la
  búsqueda de posición con CPU despierto; + bala del botón «Comprobar».
- **Diálogo «Comprobar»** (`btnCheck` TextButton en la cabecera, antes de `Ayuda`;
  `showSettingsDialog()` en `MainActivity`): recuento de radios por IO (`withContext`, muestra
  SIEMPRE en main — nunca `runBlocking` en la UI), ítems con estado ✅/❌ recalculado AL ABRIR
  (diálogo repetible, el estado es vivo, sin prefs). ⚠️ **Maña del Blackview**:
  `MaterialAlertDialogBuilder.setItems` (incluso SIN `setMessage`) NO pinta la lista en esta
  ROM — el dump de uiautomator muestra el diálogo con título/mensaje/botones pero **ningún
  listPanel** en la jerarquía. Solución: `setView` con `dialog_check.xml` (hint + ListView,
  `ArrayAdapter(simple_list_item_1)` + `OnItemClickListener`) — el mismo patrón probado de
  `dialog_bonded`/`showBondedDialog`. NUNCA volver a `setItems`/`setSingleChoiceItems` en
  esta app sin probarlo en el BL8800. Ítems con estado: batería
  (`isIgnoringBatteryOptimizations(packageName)` → `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`),
  localización del teléfono (`isProviderEnabled` GPS o NETWORK → `ACTION_LOCATION_SOURCE_SETTINGS`),
  permiso de ubicación (`CurrentLocationProvider(this).hasLocationPermission()` →
  `ACTION_APPLICATION_DETAILS_SETTINGS` con `package:`), notificaciones
  (`NotificationManagerCompat.areNotificationsEnabled()` ⚠️ método, no propiedad →
  `ACTION_APP_NOTIFICATION_SETTINGS` con `EXTRA_APP_PACKAGE`), y servicio
  (`ParkingWatchService.running`: ✅ sin acción / ❌ con ≥1 radio → `ensureService` / neutro
  «nada que vigilar» con 0 radios). `openSettings()` con `runCatching` y fallback a la ficha de
  la app si la ROM no tiene esa pantalla. `ACCESS_COARSE_LOCATION` añadido a
  `REQUIRED_PERMISSIONS` (que conste en el runtime frente a la degradación de Blackview).

## Arquitectura v0.3.3 (2026-11-22) — permiso «siempre permitido» (arregla el «Sin posición» histórico)

**Causa raíz definitiva** (ver «Verificación de v0.3.3»): el sistema (Blackview/NPOS, API 30)
**niega TODAS las entregas de ubicación a la app en segundo plano** sin `ACCESS_BACKGROUND_LOCATION`
(appops `rejectTime` coincidiendo con cada petición; fixes frescos del sistema, cero entregas al
listener). Los eventos históricos NULL (ids 5, 6, 8, 21, 22) eran todos con la app en segundo
plano; los ids 4 y 7 tenían coords porque la app estaba en primer plano. El provider propio de
0.3.2 no podía arreglarlo: es un muro del sistema.

- **Manifiesto**: `ACCESS_BACKGROUND_LOCATION` declarado (con comentario de la evidencia).
- **`MainActivity`**: el permiso se pide **en una segunda ronda obligatoria** (Android lo exige
  tras los de primer plano): one-shot `maybeShowBackgroundLocationDialog()` (prefs
  `bg_location_prompted`) encadenado al diálogo de batería (`after()` en ambos botones) y al
  callback de `permissionLauncher`; guardas: no pedir sin primer plano concedido, no pedir si ya
  está, no apilar diálogos (`infoDialog?.isShowing` + `setOnDismissListener`). El diálogo explica
  que NO es rastreo (20 s en la desconexión). Si se rechaza, la fila nueva de «Comprobar»
  (`check_background_perm`, `CurrentLocationProvider.hasBackgroundPermission()`) permite reintentar
  desde `permissionLauncher` (con primer plano) o desde la ficha de la app (sin él).
  ⚠️ La ROM muestra un **selector de 4 opciones** (no el dialog estándar de AOSP): «Permitir
  siempre» es la primera fila (540,969 en 1080×2408) — verificar bounds con uiautomator si se
  prueba en otro terminal.
- **`CurrentLocationProvider.lastKnown`**: descarta `PASSIVE_PROVIDER` salvo con permiso bg
  («siempre permitido»): con «en uso», un fix passive viejo de otra app (p. ej. Maps) podría dar
  un punto falso «dónde aparqué» (cache ajeno sin límite de edad fiable); con el permiso, el
  passive del sistema sí es legítimo. `hasBackgroundPermission()` público (lo consume también el
  diálogo «Comprobar»).
- `help_text`: bala nueva del permiso «Permitir todo el tiempo» (qué es y que no rastrea).
- Bump `0.3.3` / `versionCode 6`.

## Arquitectura v0.3.4 (2026-11-22) — cabecera artística con el nombre horizontal

**Problema reportado**: el título de `MainActivity` se veía «en vertical». No era rotación:
`uiautomator` daba `tvAppTitle bounds=[48,126][104,1183]` (56 px de ancho × 1057 px de alto =
una letra por línea). Los tres botones de la cabecera (Comprobar+Ayuda+Añadir radio ≈ 928 px
de 1080) dejaban al `TextView` con `weight=1` solo 56 px y lo partían en columnas.

**Solución elegida por el usuario (opción D «retro-póster» tras ver 4 bocetos)**: el nombre ya
NO es un `TextView`: es una ilustración de cabecera completa (`ImageView` `ivBanner`,
`src=@drawable/header_banner`, `adjustViewBounds`+`fitXY`) con el rótulo «Where's my car!»
**trazado dentro del vector** (paths, no texto): así es horizontal arriba del todo, sin riesgo
de solaparse con los botones (que pasan a una segunda fila, `gravity end`) y es accesible
(`contentDescription=@string/app_name`). Los textos reales (`app_name`) siguen en strings.xml
para launcher/notificaciones.

- **`art/gen_banners.py`** (herramienta): genera los 4 banners (A diurno, B atardecer,
  C nocturno, D retro-póster) como SVG fuente + JPG 2x (`cairosvg`, venv `/tmp/svgenv` con
  cairosvg+fontTools+PIL) y la opción D además como **`app/src/main/res/drawable/header_banner.xml`**
  (VectorDrawable, viewport 1080×270). El modelo es una lista de PRIMITIVAS (paths sin
  `transform`, gradientes lineales via `aapt:attr`, círculos→cúbicas) compartida por los tres
  renderers (SVG/JPG/VD). Escena: bosque de pinos (2 planos), coche sedán en vista lateral
  (ruedas con llantas), dueño detrás con bocanube de pensamiento «?» y sol/sombra coral.
  Rótulo: `traced_paths()` TAZA Lato Black (`/usr/share/fonts/truetype/lato/Lato-Black.ttf`,
  SIL OFL → reutilizable) glifo a glifo con fontTools y reescala las anclas a mano (VD no
  acepta `transform`); centrado por caja de TINTA (no anchos de avance). Para cambiar el texto:
  editar `TITLE` y regenerar.
- **Trampas encontradas (por evidencia, no teoría)**: ① el parser de anclas debe respetar la
  semántica de comandos (H=1 num, V=solo y, C=tres pares) o el rótulo sale descentrado;
  ② VectorDrawable exige `android:viewportWidth` (sin prefijo ⇒ crash
  «<vector> tag requires viewportWidth > 0»); ③ el espacio no tiene contorno → `pathData=""` →
  crash «Path string cannot be empty» → filtrar glifos sin contorno; ④ el espacio entre letras
  se conserva sumando avances aunque no se emita path.
- **Icono del launcher (elección E2, mismo estilo D)**: `mipmap-anydpi-v26/ic_launcher.xml` →
  adaptive-icon con `ic_launcher_foreground.xml` (escena: sol coral gigante r=27 tras el coche,
  pinos, suelo arena, core coche+brazo+bocanube con ?) + capa nueva `<monochrome>`
  (`ic_launcher_monochrome.xml`: siluetas negras; el ? queda HUECO fusionando bocanube+glifo en
  un path con `android:fillType="evenOdd"` ANTES de escalar). Fondo: `ic_launcher_background`
  crema `#F5EAD2` (era azul Material `#1565C0`). El core pasa por `fit()` a la caja (26,28,84,74)
  del viewport 108 — **r_max medido 33 ≤ 34** (zona segura del recorte del launcher). Variantes
  de preview en `art/icon_e1_coche.*` (sin peatón) y `art/icon_e2_con_dueno.*` (+`_circle.jpg`
  mocks con máscara r=34 como recorta el launcher). `to_svg/to_vector` ahora parametrizan
  viewport/tamaño dp; `rect_p` usa Q en vez de arcos `a` (VectorDrawable no los interpreta mal
  al transformar); `emit_icon` escribe los dos drawables (NO editarlos a mano).
  ~~La NOTIFICACIÓN sigue con `android.R.drawable.ic_menu_mylocation`~~ → sustituido en v0.3.5
  por `R.drawable.ic_stat_car` (silueta propia generada; ver arquitectura v0.3.5).

## Arquitectura v0.3.5 (2026-11-22) — «Opciones» unificado, idioma in-app, icono de notificación, dueño por piezas

Cuatro cambios pedidos por el usuario:

1. **Un solo botón «Opciones»** en la cabecera (`btnOptions`, TonalButton + `app:icon=@drawable/ic_options`
   — engranaje Material nuevo en `res/drawable/ic_options.xml`, `tint=?attr/colorControlNormal`).
   Desaparecen `btnCheck`/`btnHelp`/`btnAdd` del layout y de `MainActivity`. `showOptionsDialog()`
   usa `setView` con ListView propio (`res/layout/dialog_options.xml`, patrón dialog_check/dialog_bonded:
   `setItems` del builder NO pinta en el Blackview) y dispara: Comprobar→`showSettingsDialog()`,
   Añadir radio→`showBondedDialog()`, Idioma→`LanguageDialog.show()`, Ayuda→`HelpActivity`.
   El `help_text` documenta el menú (bullets «Comprobar» y «Ayuda» se mantienen + bullet «Opciones» nuevo)
   en los 8 idiomas.
2. **Idioma in-app** (`LanguageDialog.kt`, objeto nuevo): diálogos de radio (single-choice) con
   8 endónimos (`values/strings.xml`: claves `language_es…language_ru`, `translatable="false"`; el
   endónimo se muestra siempre en su propio idioma) + «Idioma del sistema» → 
   `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))`; «sistema» =
   `getEmptyLocaleList()`. `currentTag()` lee `toLanguageTags()` recortado a ISO-639-1.
   `dialog.dismiss()` ANTES de setApplicationLocales (evita window leak en la recreación).
   - Traducciones completas en `values-{en,fr,de,pt,zh,ar,ru}/strings.xml` (61 claves, SIN
     `app_name` que es `translatable="false"`); paridad de claves/placeholders/`\n` verificada con
     script (default = español, carpeta `values/` sin `values-es`).
   - Manifest: `android:supportsRtl="true"` + `android:localeConfig="@xml/locales_config"` +
     servicio metadata `androidx.appcompat.app.AppLocalesMetadataHolderService` (enabled=false,
     exported=false, `autoStoreLocales=true`) = backport appcompat 1.7 para API 30-32 (BL8800=30;
     el soporte nativo por-app es API 33+). `res/xml/locales_config.xml` con las 8.
   - árabe activa RTL real (bounds espejados, ver verificación). Nota Android: los NOMBRES de los
     canales de notificación ya creados en el sistema NO se renombran al cambiar de idioma
     (limitación de Android: los canales viven en el sistema; aceptado).
3. **Icono de notificación propio** (`res/drawable/ic_stat_car.xml`, GENERADO por
   `art/gen_banners.py::notif_prims()` + emisión al final — NO editar a mano): silueta plana blanca
   24dp/viewport24 (coche+ruedas escalados con `fit()` a (0.5,13)-(15.5,22.6) + puntitos y bocanube
   con ? HUECO en un solo path `fillType="evenOdd"`). `ParkingNotifications` (ambas: watch y saved)
   usa `R.drawable.ic_stat_car`; el sistema lo tiñe. Legibilidad a 24dp exige silueta: nada de detalle.
4. **Dueño del banner POR PIEZAS con colores** (el usuario se quejó de que era «una sombra verde»):
   `owner(person: dict, thought, outline, bubble)` (dict skin/hair/jacket/pants/shoe). Piezas:
   piernas pantalón + zapatos (`rect_p`), cuello y cara piel (`rect_p`/`circle_p` (492,90) r12),
   torso chaqueta (Q), brazo izquierdo manga+mano, brazo derecho levantado con mano a la barbilla
   (pose de pensar) y pelo (casquete calado C sobre el cráneo), TODO con contorno `#233138` sw3 como
   el coche. Paletas `PERSON_A/B/C/D` al final (D: piel `#f0c090`, pelo `#46311f`, chaqueta `#5b7290`,
   pantalón `#2c3e4d`, zapato `#233138`). `build()` cambió el parámetro `fig`→`person` y dibuja
   owner ANTES que car (coche sigue delante). En `icon_core_prims` el dueño viaja monocromo
   (`dict` todo `#233138`) porque a 8dp el detalle es barro; el gesto extra E1 (trazo `M503 116…`)
   solo se emite si `not with_owner` (E2 ya lleva el brazo propio del owner).

## Arquitectura v0.3.6 (2026-11-22) — foto por coche (miniatura en la tarjeta, grande con cambiar/borrar)

Pedido del usuario: poder añadir una foto a cada coche (cámara **o** galería), verla en pequeño y
alineada a la derecha de la tarjeta, tocarla para verla en grande, y desde ahí cambiarla o borrarla.
Sin foto: placeholder = **coche de color distinto por radio**.

1. **Almacenamiento en ficheros, NO en Room** (`ParkingPhotos.kt`, objeto nuevo): la foto vive y
   muere con la radio (id = clave ajena estable), sin migración de BD. `filesDir/photos/<id>.jpg`
   (reescalada ≤1600 px, JPEG 85) + `<id>_thumb.jpg` (≤160 px, JPEG 80) para la tarjeta. La cámara
   escribe en `cacheDir/captures/capture.jpg` (se sobreescribe) y se NORMALIZA a `photos/` al
   volver: la carpeta solo contiene JPEG nuestros. IMPORTAR = copiar la fuente a `cacheDir/staging.in`
   primero (ExifInterface necesita stream seekable; un InputStream de galería no lo es) y decodificar
   desde ese fichero dos veces (bounds+real) con `inSampleSize` en potencias de 2 — la foto de varios
   MP nunca entra entera en RAM. La **orientación EXIF se APLICA con Matrix y se reescribe el JPEG**
   (`androidx.exifinterface:exifinterface:1.3.7` añadido; BitmapFactory ignora el TAG y la cámara
   guarda la foto acostada). Escritura en `$id.jpg.tmp` + `renameTo`: una importación fallida
   (permiso revocado, imagen corrupta, disco lleno) NO destruye la foto anterior. `delete(context,id)`
   lo llama también `MainViewModel.removeRadio` (borrar radio limpia su foto).
2. **FileProvider** (manifest): `androidx.core.content.FileProvider` authority
   `${applicationId}.photos`, `exported=false`, `grantUriPermissions=true`,
   meta `FILE_PROVIDER_PATHS=@xml/file_paths` (`res/xml/file_paths.xml`: UN `<cache-path
   name="captures" path="captures/"/>` — `filesDir/photos` NUNCA se comparte; la miniatura es un
   Bitmap cargado directo). `<queries>` (que ya tenía Maps) añade intents `IMAGE_CAPTURE` y
   `GET_CONTENT image/*`: en API 30 el package visibility bloquea la resolución sin ellos y el
   launch revienta. `PhotoViewActivity` declarado con `parentActivityName=".MainActivity"` y
   `label=@string/photo_title`.
3. **Tarjeta con miniatura** (`item_radio.xml` reescrito a dos columnas): peso 1 la izquierda con
   `dotConnected/tvName/tvAddress/tvLast` intactos; derecha `ivPhoto` ImageView 56dp
   (`layout_marginStart=12dp`, padding 4dp, `scaleType=centerCrop`, fondo `@drawable/photo_frame`
   — shape rect nuevo: solid `#22000000`, corners 8dp, stroke 1dp `#33000000`), clickable+focusable.
   `RadioAdapter` recibe un tercer callback `onPhotoClick`; `bindPhoto()`: thumbnail existe →
   `setImageBitmap` + `clearColorFilter` (cd `photo_open_named`); si no → `ic_car_flat` +
   `setColorFilter(CarColors.colorFor(id), SRC_IN)` (cd `photo_add_named`; el marco NO se tiñe,
   ensuciaría el tinte). Thumbnail decodificado en el bind SIN Glide/Coil: 160 px, una imagen por
   fila, pocos ms.
4. **Placeholder de color por radio**: `ic_car_flat.xml` GENERADO por `art/gen_banners.py::car_flat_prims()`
   (misma silueta banner+ruedas, `fit` a box (2,4,22,20), negra pura — SRC_IN la tiñe; NO editar a
   mano) + `CarColors.kt`: paleta de 10 colores en `colors.xml` (`car_color_0..9`, claves existentes
   intactas) indexada por `(((radioId-1)%10)+10)%10` — estable por id, nunca coincide con la vecina.
5. **Vista grande** (`PhotoViewActivity.kt` + `activity_photo_view.xml`): `TakePicture()` con URI del
   FileProvider (sin EXTRA_OUTPUT solo sale un JPEG de ~160 px) + `GetContent("image/*")`; `!saved ||
   !exists` → limpia y fuera. `refresh()`: sin foto oculta `ivPhoto` y muestra `tvPlaceholder` + botón
   `photo_take`; con foto decodifica `loadScaled(width*2)` en IO (no ANR) y botón `photo_change`; JPEG
   corrupto → `delete` + volver al placeholder. `showPhotoActions()` abre con **2 opciones si no hay
   foto** (cámara/galería — la primera foto también puede venir de la galería) y 3 con foto (cambiar
   cámara/galería, borrar con confirmación). Diálogo con el ListView propio de `dialog_list.xml`
   (`dialog_options.xml` renombrado, id `list`; también lo usa ya `showOptionsDialog` de MainActivity
   — un único patrón de menú de lista en la app). Al volver a MainActivity, `onResume()` hace
   `notifyDataSetChanged()` (la miniatura no cambia por el Flow de la BD).
6. **Traducciones**: 15 claves `photo_*` (incluida `photo_open`, contentDescription estático del
   `ivPhoto` del layout) + bullet de la miniatura en `help_text`, en los 8 idiomas; paridad
   verificada (76 claves translatable/locale, placeholders y `\n` idénticos).
7. **Fix de reproducibilidad del generador**: `gen_banners.py` usaba `hash(name)` (sembrado por
   proceso en Python) para el bosque de cada banner → cada ejecución cambiaba los banners commiteados.
   Ahora `zlib.crc32(name.encode()) % 99` (determinismo verificado sha256 entre dos ejecuciones). Los
   banners/SVG/JPG regenerados en esta tanda vienen de ese cambio + `ic_car_flat`.

## Arquitectura v0.4.0 (2026-11-24) — Android 17 (API 37) + preparación para Play

**Objetivo**: primera versión publicable con `targetSdk = 37` (directiva 2026-11-15, TODO §3) y
dejada lista para subir a Play (TODO §2): toolchain moderno, firma de subida, AAB y material de
listado. `minSdk = 30` NO cambia (directiva: el BL8800 sigue siendo el banco de pruebas).

### Toolchain (renovado a fondo)

| Pieza | Antes (0.3.6) | Ahora (0.4.0) |
|---|---|---|
| AGP | 8.7.3 | **9.5.2** (9.x es el primero que admite compileSdk 37) |
| Gradle (wrapper) | 8.9 | **9.6.0** (`gradle-9.6-bin.zip` NO existe: debe ser `9.6.0`; `networkTimeout=120000` en el wrapper, con 10 s la descarga petaba) |
| Kotlin | plugin `org.jetbrains.kotlin.android` | **integrado en AGP 9** (el plugin ya NO se declara en el `plugins {}` raíz) |
| KSP | 1.0.x–2.x emparejado a KGP | **2.3.14** (desde KSP 2.3 la versión ya NO va ligada a la de Kotlin) |
| compileSdk / targetSdk | 34 / 34 | **37 / 37** (platform `android-37.0`, build-tools `37.0.0`) |
| Room / KSP | 2.6.1 | 2.8.5 |
| core-ktx, appcompat, material, lifecycle, coroutines… | varios | 1.19.1 / 1.8.0 / 1.14.0 / 2.11.1 / 1.11.0 + exifinterface 1.4.2, constraintlayout 2.2.2, recyclerview 1.4.0 |

- JDK: sigue Temurin 21 en `~/jdk21` (`org.gradle.java.home` intacto); AGP 9.5.2 va bien con 21.
- Sin `kotlinOptions.jvmTarget`: AGP 9 usa el `compileOptions` (17) por defecto.

### Comportamientos target 35/36/37 auditados

- **Edge-to-edge obligatorio** (target 35+; en 16/17 el opt-out
  `windowOptOutEdgeToEdgeEnforcement` ya no vale): fichero nuevo `ui/SystemBars.kt` con
  `fun View.padForSystemBars()` → el root de cada activity recibe como **padding** los insets
  `systemBars() or displayCutout()` (`ViewCompat.setOnApplyWindowInsetsListener`). Llamado tras
  `setContentView` en las 4 activities (Main, Locations, Help, PhotoView).
  **GATE `if (Build.VERSION.SDK_INT < 35) return`**: en API 30–34 (BL8800) la ventana NO es
  edge-to-edge y those insets duplicarían la banda superior → diseño idéntico al de 0.3.6 en el
  teléfono. Los diálogos Material gestionan sus insets solos.
- Checklist del resto: sin `ActivityOptions.MODE_BACKGROUND_ACTIVITY*`, sin reflection, sin SMS,
  sin `System.load`; los 3 `PendingIntent` ya `FLAG_IMMUTABLE`; `ContextCompat.registerReceiver`
  con `RECEIVER_NOT_EXPORTED` (MainActivity:119) y `RECEIVER_EXPORTED` (servicio, sistema);
  `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)` en 34+ ya
  presente; manifest intacto (exported, permisos y FGS type correctos para 37).

### Lint

AGP 9 ejecuta `lintVitalRelease` (antes pasaba): salieron errores `MissingPermission` falsos
positivos (el gate real es el helper propio `bluetoothListPermissionGranted`, que lint no
reconoce; mismo patrón ya usado en `ConnectionStatus.kt`). Arreglado con
`@SuppressLint("MissingPermission")` + comentario en `MainActivity.showBondedDialog`,
`ParkingNotifications.notifyWatch` y `ParkingNotifications.showSaved` (sin POST_NOTIFICATIONS,
`notify()` es no-op silencioso). `lintDebug` queda limpio (0 errores).

### Firma de subida (Play App Signing)

- `keys/upload-keystore.jks` (RSA 2048, alias `upload`, validez 30 años, DN `CN=Where's my car upload…`) +
  `keystore.properties` (contraseña aleatoria `openssl rand -hex 16`). **AMBOS en `.gitignore`**
  (bloque «firma de subida (NUNCA versionar)»); `keystore.properties` chmod 600. La contraseña
  NO vive en el repo ni en ningún sitio versionado.
- `app/build.gradle.kts`: `signingConfigs.release` se crea **solo si existe** `keystore.properties`
  (en CI/sin él, release compila sin firmar). ⚠️ `storeFile` debe anclarse con
  `rootProject.file(...)` (con `file(...)` resuelve contra `app/` → `validateSigningRelease` falla).
- Play App Signing (clave de firma gestionada por Google) se activará en el Console al subir:
  este keystore es solo **upload key**. Cert: SHA-256
  `93dbfeaf6a81c5af402f1f86fefa8e9a11dc9fe5c31ef76a9c1f6537ae468e97`, SHA-1
  `8189036acef0310851ded6323660ffdf910af1bc`.

### Artefactos y verificación de firma

- `assembleDebug`, `assembleRelease`, `bundleRelease`, `lintDebug` → **BUILD SUCCESSFUL** (2026-11-24).
- `aapt2 dump badging` (build-tools 37.0.0) de los 2 APKs: `versionCode 10 / 0.4.0 / targetSdkVersion 37 / compileSdkVersion 37`.
- `apksigner verify --print-certs app-release.apk` → V2, cert de subida ✓.
- `app-release.aab` firmado con la upload key: la firma va en `META-INF/UPLOAD.SF/RSA` en la raíz
  del bundle (`apksigner verify` sobre el AAB da «Missing AndroidManifest.xml» — herramienta
  equivocada). Prueba real: `bundletool build-apks` con el keystore → los 82 split APKs salen
  **V3 firmados con el mismo SHA-256** ✓. `bundletool validate` pasa. bundletool 1.18.2 en `/tmp/bundletool.jar` (no versionado).

### Material de Play generado

- `art/play/storeicon_512.png` (512×512, desde `art/icon_e2_con_dueno.jpg`).
- `art/play/feature_graphic_1024x500.png` (banner D retro centrado sobre `#F5EAD2`).
- `PLAY_LISTING.md`: textos ES/EN (título/descripciones), Data safety, justificaciones de
  permisos y borrador de política de privacidad (falta URL pública: la aloja el usuario).
- Capturas: **TOMADAS de la 0.4.0 en el BL8800 Pro (2026-11-25)**: `art/play/screenshot_main.png`,
  `art/play/screenshot_check.png`, `art/play/screenshot_help.png` (1080×2408) — sustituyen a las
  viejas de 0.3.6 (`art/live_*.png`).

## Verificación de v0.4.0 (2026-11-25, BL8800 Pro por adb) ✅ instalada con datos restaurados

Instalada y verificada **en el BL8800 Pro** (Blackview, Android 11/API 30, serial
`BL8800PE…03011` — el mismo de siempre; `getprop` aclara el modelo exacto). **OJO**: con
target 37 + keystore debug nuevo de esta máquina, `install -r` sobre la 0.3.6 dio
`INSTALL_FAILED_UPDATE_INCOMPATIBLE` (firmas distintas) → protocolo aplicado: `run-as tar` de
`databases/ shared_prefs/ files/` → uninstall → install → restore (BD, prefs y ficheros OK).

- `dumpsys package`: `versionCode=10 versionName=0.4.0 targetSdk=37` ✓. Sin crashes en logcat.
- **Datos conservados**: las 3 tarjetas con MAC y «Última desconexión: Hace 14/13 horas / Ayer»;
  placeholders `Añadir foto a <nombre>` (el usuario tenía las fotos borradas ya). Miniaturas en
  bounds idénticos a 0.3.6 (`[840,577][1008,745]` etc.).
- **One-shot de «Ubicación «siempre permitida»»**: apareció al borrar el flag `bg_location_prompted`
  (viajaba en la copia) → «Conceder» → selector de 4 opciones de la ROM → «Permitir siempre» →
  `ACCESS_BACKGROUND_LOCATION granted=true (restricted)` ✓.
- **Comprobar**: 6/6 ✅ (batería exenta —whitelist restaurada por adb:
  `user,com.juanca.wheremycar,10603`—, localización, permiso, «siempre», notifs, **servicio en
  marcha** `isForeground=true channel=watch` con notificación y `ic_stat_car` ✓).
- **Opciones** (Comprobar/Añadir radio/Idioma/Ayuda) y **Ayuda** (help_text completo) ✓.
- **Edge-to-edge**: NO activo aquí (gate `<35` hace `return`) — diseño idéntico a 0.3.6
  confirmado en el dump: banner `[0,78][1080,348]` (arranca bajo la barra de estado de 78 px,
  como siempre). La rama API 35+ (padding de insets) se verificó aparte en emulador (abajo).
- **Capturas de Play tomadas** (`adb exec-out screencap`, 1080×2408, v0.4.0):
  `art/play/screenshot_main.png` (lista con banner y tarjetas),
  `art/play/screenshot_check.png` (diálogo Comprobar 6/6 ✅),
  `art/play/screenshot_help.png` (Ayuda). Distintas entre sí verificado por histogramas/píxeles.

### Edge-to-edge verificado en emulador API 35 (2026-11-25, AVD `api35`)

- **KVM YA funciona**: `jacse` (admin de jacse2008 — `juanca` NO tiene sudo aquí; OJO: la
  terminal del usuario suele estar en `juanca-fw`, otra máquina por Tailscale) añadió `juanca`
  al grupo `kvm` en **jacse2008**. Sin re-login: lanzar SIEMPRE con `/usr/bin/sg kvm -c
  "<sdk>/emulator/emulator -avd api35 …"` (redirigir stderr `</dev/null` en bash o servir como
  servicio; si no, `sg` pide contraseña y cuelga).
- **El AVD `api37` está ROTO**: creado con `target=android-0` (cmdline-tools viejos) y la imagen
  `system-images;android-37.0;google_apis;x86_64` (rev 8) + emulator 37.3.10 hace
  **crash-loop de surfaceflinger** (`Fatal signal 6 … RegionSampling`, ~50 abortos; `service
  check window → not found`) con `-gpu swiftshader_indirect` Y con `-gpu guest` (→lavapipe/
  ANGLE). Bug conocido (issuetracker 546200928 «surfaceflinger crash-loops on SwiftShader»,
  imágenes 37.x). **No usar api37; usar `api35`** (imagen `system-images;android-35;
  google_apis;x86_64` recién bajada, AVD creado con target correcto): arranca en ~40-80 s con
  `-no-window -gpu swiftshader_indirect -accel on -memory 2048` y surfaceflinger estable.
  (`api37arm`: inútil, sin KVM no hay arm64 en x86_64 con el emulator 37.)
- **adb con el emulador**: el servidor del snap (5037) daba `protocol fault` hasta a sus propios
  clientes → `ANDROID_ADB_SERVER_PORT=5039 adb kill-server && adb …` arranca servidor propio que
  VE el emulador (`emulator-5554 device`; si `adb devices` sale vacío tras arrancar el emulador,
  `kill-server` + `start-server` fuerza rescan). El BL8800 sigue necesitando el adb de 5037.
- **Prueba real** (API 35, 1080×2400, release APK firmado): sin FATAL; una vez descartado el
  one-shot de batería («Keep the logging alive» → whitelist por adb antes), en el dump de
  MainActivity: banner/ImageView `"Where's my car!"` `[0,63][1080,332]` (inset statusBars=63 px,
  NO solapado), botón Options `[735,332]…`, RecyclerView `[0,469][1080,2337]` con inset
  navigationBars `[0,2337][1080,2400]` → **el padding inferior exacto**: `padForSystemBars()`
  actúa como se diseñó en ≥35. «Check settings» (locale EN del emulador): batería/localización/
  permiso/notifs ✅ y «• Service stopped (no radios marked: nothing to watch)» — informativo,
  NO ❌ (auto-stop por diseño con BD vacía; el servicio sí se relanza al marcar radios, probado
  en BL8800). Menú Options/Ayuda OK. ANR puntual de System UI (swiftshader con CPU al límite,
  nada que ver con la app). Capturas: `art/live_e2e_home.png`, `art/live_e2e_options.png`,
  `art/live_e2e_check.png` (1080×2400).
- Con esto **la 0.4.0 queda verificada end-to-end en API 30 (BL8800 Pro) Y API 35 (emulador)**;
  API 36/37 reales solo falta si se quisiera para otras cosas (el gate de insets es ≥35).

## Verificación de v0.3.6 (2026-11-22, BL8800 por adb) ✅ instalada con datos conservados

- `install -r` del `app-debug.apk` → `dumpsys package` = `versionCode=9 versionName=0.3.6`.
- **Miniaturas en las 3 tarjetas** (uiautomator): `ivPhoto` a la derecha en las tres,
  `[840,577][1008,745]` (Coche Pequeño), `[840,892][1008,1060]` (Coche Temporal),
  `[840,1207][1008,1375]` (Opel Astra), `clickable=true`, content-desc
  `Añadir foto a <nombre>` (sin foto) / `Ver la foto de <nombre>` (con foto).
- **Placeholder de color distinto por radio** (firma de color sobre `screencap`, tolerancia ±16
  sobre la zona interior de cada `ivPhoto`): Coche Pequeño `car_color_5` `#3B8F95` (16.2%),
  Coche Temporal `car_color_3` `#8A5FA8` (16.2%), Opel Astra `car_color_6` `#A8496A` (16.2%).
  Tres colores distintos de la paleta, los tres con la misma cobertura (los 3 son radios de ids
  distintos; la fórmula `((radioId-1)%10)` se comprueba con esto).
- **Vista grande** (tap en `ivPhoto` de Opel Astra): `mCurrentFocus` →
  `PhotoViewActivity`; `tvTitle` = «Opel Astra», `tvPlaceholder`
  «Este coche todavía no tiene foto.\nPulsa «Hacer una foto» para ponerle una.», `btnAdd`
  «Hacer una foto». Sin foto el diálogo de acciones ofrece **2 opciones** (cámara + galería),
  comprobado: «Hacer una foto nueva» / «Elegir de la galería» / Cancelar.
- **Galería de extremo a extremo**: imagen de prueba 1600×1200 en `/sdcard/Pictures/` +
  `MEDIA_SCANNER_SCAN_FILE`; «Elegir de la galería» abre el **PhotoPicker del sistema**
  (`com.google.android.providers.media.module` — el selector por defecto en API 30, el
  `<queries>` con `GET_CONTENT image/*` lo resuelve). Al seleccionar: antes FALLABA (ver el
  bug de abajo); tras el fix, `files/photos/7.jpg` (35 KB, reescalado) + `7_thumb.jpg` (2.6 KB),
  `ivPhoto` visible, `btnAdd` = «Cambiar foto». Firma de color en la imagen grande: rojo testigo
  `(230,80,80)` = 30.4% del área de `ivPhoto` (la imagen de verdad, no el placeholder).
  En la lista, la miniatura de Opel Astra pasó a mostrar la foto: rojo testigo **81.9%** en la
  miniatura y el tinte de paleta bajó a 0.1% (las otras dos tarjetas conservan sus tintes intactos).
- **Diálogo con foto presente**: **3 opciones** — «Hacer una foto nueva» / «Elegir de la galería» /
  «Borrar la foto» + Cancelar. «Borrar la foto» → confirmación «Borrar foto» + «¿Borrar la foto de
  Opel Astra? Podrás ponerle otra cuando quieras.» con `Quitar`/`Cancelar`. `Quitar` → placeholder
  restaurado, `files/photos` **vacío** y sin restos de `staging.in`/`captures`.
- **Cámara de extremo a extremo**: «Hacer una foto nueva» → `com.mediatek.camera/.CaptureActivity`
  (la app de cámara de Blackview). El obturador **no tiene content-desc** en ese dump: el tap
  central de la barra inferior no disparaba; el disparo entró con `KEYCODE_VOLUME_UP` y luego el
  ImageView de la derecha pasó a llamarse `Done` (revisión post-captura) → tocarlo confirmó y
  volvió a `PhotoViewActivity` con la foto. `cache/captures/capture.jpg` = 6.7 MB y
  `files/photos/7.jpg` = **878 KB** (reescalado ≤1600 px desde 6.7 MB) + `7_thumb.jpg` 8.7 KB.
  `cache/captures` NO se limpia (el `captureFile` se sobreescribe en la siguiente captura; es
  cache, el sistema la reclama). La cámara requiere interacción real (volumen/dedos): con adb solo
  se pudo disparar por tecla de volumen, **no** localizando el obturador por UI.
- **Limpieza tras probar**: foto borrada desde la app (confirmación `Quitar`) y
  `wmc_test_photo.jpg` eliminado de `/sdcard/Pictures/` + rescan. El teléfono queda sin fotos de
  la app y sin basura de prueba.
- **BUG ENCONTRADO Y ARREGLADO en vivo (importante)**: la primera importación de galería fallaba
  con «No se pudo usar la imagen». Causa: `stagingFile(context)` hacía `.apply { delete() }` **en
  el getter**; `import()` llamaba al getter ANTES de `copyToStaging`, así que borraba el fichero
  que `copyToStaging` acababa de escribir y `ExifInterface(staging.path)` lanzaba
  `FileNotFoundException` (visible solo instrumentando con `Log.w` — el catch silencioso lo
  convertía en el aviso genérico). Fix: `stagingFile` es ahora un **getter puro**; el borrado lo
  hace `copyToStaging` (`FileOutputStream` trunca) y el `finally` de `import`. Lección: un getter
  con efectos secundarios + llamadas múltiples = self-truncation; y un `catch { false }` sin log
  hace invisible un `ENOENT`. Los logs de diagnóstico se RETIRARON tras el fix (el repo solo usa
  `Log` en `CurrentLocationProvider`).
- Capturas guardadas: `art/live_photo_big.png` (vista grande con la imagen de prueba),
  `art/live_photo_cards.png` (3 tarjetas: miniatura con foto + 2 placeholders tintados),
  `art/live_photo_cam_big.png` y `art/live_photo_cam_cards.png` (foto tomada con la cámara).

## Verificación de v0.3.5 (2026-11-22, BL8800 por adb) ✅ (sobre la 0.3.4 instalada)

`assembleDebug` OK tras arreglar `firstMatch` inexistente en LocaleListCompat (usar `toLanguageTags()`)
→ `install -r` SUCCESS (datos conservados), `versionCode=8 versionName=0.3.5`. uiautomator en la app:
`btnOptions [653,348][1056,492]` «Opciones»; diálogo Opciones con 4 filas + «Cerrar»:
`[99,840][981,984]` Comprobar, `[…,987…1131]` Añadir radio, `Idioma [99,1134][981,1278]`, `Ayuda […,1281,1425]`;
diálogo Idioma con 9 radios (sistema + Español/English/Français/Deutsch/Português/中文/العربية/Русский).
**Cambio a inglés EN VIVO**: tap en English → la activity se recrea sola → textos en inglés reales en el dump
(`Options`, `Last disconnection: Yesterday / 2 days ago / 6 hours ago`) — el backport de appcompat funciona en API 30.
**Árabe RTL**: botón espejado a la izquierda `btnOptions [24,348][357,492]`, textos «خيارات» y tarjetas en árabe
(«آخر انقطاع: أمس»); restaurado a «Idioma del sistema» al final (vuelve a [653…]; el dump de cabecera en
español confirma la restauración). `ivBanner [0,78][1080,348]` idéntico a v0.3.4.
**Icono de notificación**: `dumpsys notification` → `icon=Icon(typ=RESOURCE pkg=com.juanca.wheremycar id=0x7f07009f)`
y `aapt2 dump resources` mapea `0x7f07009f = drawable/ic_stat_car` (la notificación permanente ya pinta el coche).
**Dueño nuevo EN VIVO**: firma de color en el recorte de la cabecera del screencap: chaqueta 15.2%, pantalón 4.2%,
piel 2.2%, pelo 0.4% → la figura ya no es una mancha; captura `art/live_header.png` y zoom `art/owner_zoom.png`.
`dumpsys notification_manager` no existe en API 30 (es `dumpsys notification`).

## Verificación de v0.3.4 (2026-11-22, BL8800 por adb) ✅ (sobre la 0.3.3 instalada)

`assembleDebug` OK (crash inicial del vector: `viewportWidth` sin `android:` y `pathData=""` del
espacio; ambos corregidos en el generador) → `install -r` OK, sin crash: `mCurrentFocus` =
MainActivity. uiautomator: `ivBanner` bounds `[0,78][1080,348]` (banner horizontal ocupando todo
el ancho, 270 px de alto a escala 1080) con `content-desc="Where's my car!"`; fila de botones
debajo sin solaparse: `btnCheck [128,348][415,492]`, `btnHelp [415,348][679,492]`,
`btnAdd [679,348][1056,492]`. El `tvAppTitle` ya no existe en el layout. Bump a **0.3.4/7**
(aprobado por el usuario) instalado con `adb install -r` → `versionCode=7 versionName=0.3.4`.
**Icono E2**: `assembleDebug` OK y `install -r` OK. Verificación del render EN VIVO: tile del
cajón `[798,1036][1056,1343]` con `content-desc="Where's my car!"`; firma de color del recorte
del icono sobre `screencap`: coral 18.2%, crema 14.1%, arena 11.6%, coche 2.0%, pino 1.5%,
**azul viejo `#1565C0` = 0.0%** → el launcher ya pinta el icono nuevo. Zoom en
`art/launcher_tile_zoom.jpg`, captura completa en `art/launcher_icon_check.png`.
Mocks de recorte con máscara r=34 en `art/*_circle.jpg` (verificados: core íntegro).

## Verificación de v0.3.3 (2026-11-22, BL8800 por adb) — ✅ PRUEBAS GPS COMPLETAS

**Instalada `adb install -r` → SUCCESS** (datos conservados; `versionCode=6 versionName=0.3.3`;
el `install -r` conserva el permiso «siempre permitido» ya concedido y la whitelist de batería).
APK debug ~24 MB.

- ✅ **Diálogo one-shot «Ubicación «siempre permitida»»** renderizado al lanzar (battery ya
  prompted → encadenado en la misma pasada): dump con título/mensaje/botones «Ahora no» (centro
  507,1767) y «Conceder» (781,1767). Al tocarlo, la ROM presenta el selector de 4 opciones
  (Blackview/NPOS, OMS — «Permitir siempre», no es el dialog de AOSP; tap en 540,969).
  Tras conceder: `dumpsys package` → `ACCESS_BACKGROUND_LOCATION: granted=true,
  flags=[USER_SET|RESTRICTION_INSTALLER_EXEMPT]`; el appop COARSE deja de aparecer degradado.
- ✅ **Tanda 1 (pantalla encendida, SIN permiso bg, APK 0.3.2) — FALLÓ**: desconexión real de
  auriculares 78:83 a las 10:52 → único log `LocationProvider: sin posición tras 20s`; evento
  id 22 con coords NULL. Mismo instante: `dumpsys location` con fixes frescos del sistema
  (network hAcc=18, fused hAcc=100 de ~2 min antes) → al provider NO le llegó ninguna entrega.
  appops: `FINE_LOCATION: allow; rejectTime=+3m28s` y `MONITOR_LOCATION` rejectTime idénticos =
  **el sistema nos negó la entrega en background** (la app estaba en segundo plano: pid 19917
  criado a las 00:35, focus en WhatsApp/YouTube). Esto explica los ids 5, 6 y 8 (todos
  «Sin posición» con la app en segundo plano) y los ids 4 y 7 (coords OK: app en primer plano).
- ✅ **Tanda 3 (pantalla encendida, CON «siempre permitido»)**: reconexión de auriculares +
  `logcat -c`; desconexión a las 11:44:13 → `LocationProvider: posición [coordenada omitida]
  hAcc=19.701m proveedor=network`; **evento id 23 con coords, `recovered=0`** (BD con db+wal).
- ✅ **Tanda 2/caso duro (PANTALLA DORMIDA ~40 s antes de desconectar)**: `KEYCODE_SLEEP` +
  40 s (`mWakefulness=Asleep`) → auriculares apagados a las 11:50:47 (ACL Disconnected) →
  20 s después `posición [coordenada omitida] hAcc=100.0m proveedor=network` → **evento id 24
  con coords**. El sistema reactivó el network provider él solo (`GnssLocationProvider: GNSS HAL
  Requesting location updates from network provider for 10000 millis` + `Error getting cell
  location info.` y, a los 10 s, `Removing location updates from network provider`); nuestra
  app mantuvo CPU despierto (wakelock: appops `WAKE_LOCK ... duration=+20s22ms`) y la entrega
  llegó 20 s después del ACL. Precisión degradada (100 m por no poder leer cell info en sueño)
  pero posición correcta: el punto real era la casa del usuario (coordenada omitida por
  privacidad).
  Lectura tras `KEYCODE_WAKEUP` + swipe.
- ✅ **Reinstalación limpia tras force-stop (regresión del §4 de TODO) NO hizo falta**: el
  one-shot del permiso bg no vuelve a salir (clave `bg_location_prompted`), el selector de
  permisos no es necesario de nuevo; `install -r` no resetea permisos USER_SET.
- ⚠️ **Mañanilla nueva detectada (v0.3.2 → v0.3.3)**: el diálogo one-shot de batería se encadena
  al del permiso bg (`maybeShowBatteryDialog().after()` + callback del launcher + guardas
  `infoDialog?.isShowing`) porque la primera vez que se lanza la app tras instalar 0.3.3 ambos
  se disparaban en `onCreate` y se apilaban; ahora batería → (cerrar) → bg.

## Verificación de v0.3.2 (2026-11-22, BL8800 por adb) — tandas incompletas (ver v0.3.3)

**Instalada `adb install -r` → SUCCESS** (datos conservados; `versionCode=5 versionName=0.3.2`).
APK final: ~24 MB (debug, sin R8, ya sin Play Services).

- ✅ **Recientes**: tras lanzar con `monkey`, `dumpsys activity recents` marca la task de la
  app con **`isExcluded=true`** (el flag hace su trabajo: la task existe para el sistema pero
  el launcher la oculta → nadie puede deslizarla). Captura del cajón en `/tmp/recents.png`.
- ✅ **Servicio vivo**: `dumpsys activity services` → `isForeground=true foregroundId=1`
  (canal `watch`) tras el relanzamiento.
- ✅ **Diálogo «Comprobar»** (tras el fix del `setItems`, ver arquitectura): el dump muestra
  los 5 ítems con estado real: ✅ batería exenta (la whitelist sobrevivió al `install -r`:
  `user,com.juanca.wheremycar,10602`), ✅ localización activada, ✅ permiso de ubicación,
  ✅ notificaciones, ✅ servicio en marcha. Cada acceso directo verificado tocándolo:
  batería → `HighPowerApplicationsActivity`, localización → `LocationSettingsActivity`,
  permiso → `InstalledAppDetails`, notificaciones → `AppNotificationSettingsActivity`
  (volver con Atrás reanuda la MainActivity); el ítem del servicio no abre nada (informativo,
  `mCurrentFocus` sigue siendo la app). Al volver de Ajustes el diálogo se reabre con estado
  vivo (botón «Comprobar» otra vez → mismo ✅).
- ✅ **Ayuda**: `HelpActivity` pinta el `help_text` nuevo con la bala de «Comprobar» y sin el
  aviso de deslizar (dump de texto).
- ⚠️ **Prueba GPS con desconexión real EN CURSO (2026-11-22 ~10:30)** — pausada por reboot del
  portátil del usuario. Estado al cerrar: BT ON (usuario lo encendió 10:29 desde SystemUI) y
  conectado **[MAC omitida] «Coche Pequeño» (auriculares pequeños)** — es radio MARCADA,
  vale para la prueba (`mActiveDevice`, HeadsetStateMachine Connected); servicio vivo
  `isForeground=true`. **`svc bluetooth disable` NO funciona hoy en esta ROM**: rechazado en
  silencio (logcat `checkPackage(): null packageName from 2000`, dos intentos 10:36 y 10:38;
  en el Enable log de la ROM no quedó ningún `Disabled` y `settings global bluetooth_on`
  seguía en 1; `cmd bluetooth_manager` → «No shell command implementation»). NO seguir
  forcejeando con el toggle del teléfono: **simular la caída de radio APAGANDO LOS PROPIOS
  AURICULARES** (apagarlos o meterlos en la caja → desconexión real, que es justo lo que hace
  la radio del coche al apagar el contacto). `logcat -c` hecho ~10:33, cero logs de
  `LocationProvider` desde entonces (no llegó a haber desconexión).
  **Reanudar así**: con auriculares conectados → `logcat -c` → usuario apaga auriculares →
  ~25-30 s → `adb logcat -d -v time | grep LocationProvider` (caminos: «posición obtenida…» /
  «sin lectura nueva; se usa la última conocida» / «sin permiso» / «proveedores apagados») y
  extraer la BD (`exec-out run-as com.juanca.wheremycar cat databases/wheresmycar.db` **+
  `-wal` SIEMPRE** → python3 sqlite3 `disconnection_events`: evento NUEVO con coords y
  `recovered=0`) → repetir la tanda con **pantalla dormida ~40 s** (`input keyevent
  KEYCODE_WAKEUP` + swipe antes de leer) → usuario enciende auriculares para reconectar.
  Antes de tocar la pantalla (`input tap`): `dumpsys window | grep mCurrentFocus` — 10:40 era
  de YouTube (el usuario usando el móvil); NO invadir su sesión.
- ℹ️ **Causa raíz del GPS confirmada en vivo**: `appops get` sigue dando `COARSE_LOCATION:
  foreground` (solo primer plano) con FINE concedida — el provider nuevo con wake-lock es la
  contramedida; si aun así diera null CON pantalla encendida y fixes del sistema, pedir al
  usuario «siempre permitido» en Ajustes → Aplicaciones → Where's my car! → Ubicación y
  comparar con el punto azul de Google Maps.
- ℹ️ Nota de ajetreo externo a las 00:43 (NO es nuestro): el usuario abrió WhatsApp y la
  pantalla de vinculación; un `am start BLUETOOTH_SETTINGS` nuestro coincidió con un crash del
  `com.android.settings` de la ROM (`AvailableMediaDeviceGroupController` NPE al abrir
  `ConnectedDeviceDashboardActivity` con BT apagado). Evitar abrir Ajustes→Bluetooth por intent
  en esta ROM; la ruta del diálogo usa pantallas que sí funcionan (verificadas arriba).

## Verificación de v0.3.1 (2026-11-17, en el BL8800 por adb)

- `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL (APK 13.7 MB). **Entorno nuevo en esta casa**:
  Android Studio snap trae el SDK en `~/Android/Sdk` (SDK 34 + build-tools 34.0.0 + platform-tools
  37); JDK 17/21 JRE del sistema NO sirven para compilar (falta `jlink`/`jdk.compiler`): se
  instaló **Temurin JDK 21 completo en `~/jdk21`** y `gradle.properties` fija
  `org.gradle.java.home=/home/juanca/jdk21` (en `local.properties` Gradle lo ignora). `local.properties`
  (no versionado) con `sdk.dir=/home/juanca/Android/Sdk`. El `debug.keystore` nuevo (2026-11-17)
  NO coincide con el del móvil → `install -r` da `INSTALL_FAILED_UPDATE_INCOMPATIBLE`: ciclo
  limpio uninstall/install con datos **respaldados y restaurados** (`/tmp/wmcbd2/` en su día; hoy
  no hace falta copia: se perdió la firma vieja, no los datos — restaurados de `respaldo_completo.db`).
- API 30: `pm grant android.permission.BLUETOOTH_CONNECT` → `Unknown permission` (no existe; la
  app usa `BLUETOOTH` normal de instalación ≤30, concedida).
- **Migración v1→v2 verificada**: `PRAGMA user_version` = 2; columna `recovered` añadida con los
  eventos 4-8 intactos (`recovered=0`); radios intactas. ⚠️ La BD va por WAL: para volcarla hay
  que copiar también `wheresmycar.db-wal` (el `cat databases/wheresmycar.db` a secas no ve lo
  último — esto casi hace falsar un evento que SÍ estaba).
- **Escenario del bug reproducido y corregido**: force-stop (=`adb shell am force-stop
  com.juanca.wheremycar`, simula el deslizar de recientes) + marca huérfana inyectada en prefs
  (`watch_connected_[MAC omitida]` = hace 30 min, radio marcada y BT apagado en mesa; NUNCA
  broadcast de desconexión) + reabrir con `monkey` → **evento id 9 `recovered=1`, coords NULL,
  timestamp = la marca exacta**, notificación canal `result` id 9 importance 3, marca consumida
  (prefs vuelven a tener solo `battery_prompted`). **Reabrir otra vez → sin duplicado** (6 eventos,
  único recuperado el 9). Ojo: con la pantalla apagada la activity no corre `onStart` → el primer
  intento no disparaba; desbloquear antes de reabrir es parte del test.
- ~~No probado en mesa: la rama «radio sigue conectada → no inventar» y el caso con foto poco fiable
  (`null`) — quedan para la prueba real del usuario (exige conexión real).~~ **CERRADA
  (2026-11-24)**: cubierta de hecho en las tandas de v0.3.3 — auriculares marcados conectados con
  marcas activas, cero eventos fantasma en los relanzamientos (solo los ACL reales ids 23/24).
- ⚠️ **La app YA NO está en la whitelist deviceidle** (el uninstall limpió el ajuste manual que el
  usuario había hecho): volver a pedirle que la ponga «Sin restricción» antes de la prueba en el
  coche. → **HECHO (2026-11-18)**: `user,com.juanca.wheremycar,10602` en
  `dumpsys deviceidle whitelist` (y sobrevivió a todos los `install -r` posteriores).

## Verificación de v0.3.0 (2026-11-15, en el BL8800 por adb)

- `./gradlew :app:assembleDebug -q` → **BUILD SUCCESSFUL** (exit 0), APK 13.7 MB,
  `adb install -r` (datos conservados: radios «Coche Temporal» y «Coche Pequeño» intactas).
- Lanzada con `monkey -p … LAUNCHER 1` (NUNCA `am start -W`). `dumpsys activity services`:
  `ParkingWatchService` `isForeground=true foregroundId=1` (canal `watch`), notificación fija
  visible «Atento a tus radios del coche. Toca para abrir la app.» (bigText en
  `dumpsys notification --noredact`), canales `watch` (imp 2) y `result` (imp 3) creados.
- **El killer de Blackview NO volvió a matar el proceso** (pid estable ~5 min post-launch; sin
  `Force stopping … from pid 2710` en logcat tras el arranque — antes mataba a ~1 s). Warning
  conocido inofensivo en logcat: «Foreground service started from background can not have
  location/camera/microphone access» (arranque desde FallbackReceiver; el servicio real sigue
  vivo como foreground; el GPS no se usa en ese camino mínimo).
- El teléfono se desconectó del USB a continuación (el usuario lo tenía en mano). **El usuario
  YA configuró la app «sin optimización de batería» a mano** (2026-11-15). ~~Pendiente al
  reconectar: `adb shell dumpsys deviceidle | grep -i wheremycar` (debe aparecer) y la
  **prueba real** del usuario: conectar la radio marcada → fija «Conectado a X…»; bajar del
  coche (desconexión real) → evento NUEVO con coords en `disconnection_events` + notificación
  «Ubicación del coche guardada» → tap abre Maps.~~ (No simular desconexiones por adb broadcast:
  solo pruebas reales del usuario.) **CERRADA (2026-11-24)**: whitelist verificada por adb el
  2026-11-18; la desconexión real con coords quedó probada en las tandas de v0.3.3 (ids 23/24) y
  la notificación `result` se vio publicar en vivo en v0.3.1 (id 9); el escenario «bajar del
  coche con la app deslizada» ya no existe (`excludeFromRecents` desde v0.3.2).

## Contexto 0.2.0 (resumen; detalle completo en el historial de git)

- Flujos verificados en el teléfono (añadir/eliminar/ubicaciones/Maps/Ayuda). Bugs históricos
  relevantes: `BluetoothManager` ≠ `BluetoothAdapter`; `BLUETOOTH_CONNECT` no existe en API 30
  (gates por versión en `MainActivity.companion.bluetoothListPermissionGranted`); receiver de
  manifest debe ser `exported="true"` (broadcast de otro uid); `location_when` sin "Hace" doble.
- Diagnóstico que motivó la v0.3.0: con la app cerrada el receiver funcionaba A MENUDO (3
  eventos reales) pero Blackview mataba el proceso a ~1 s de cada arranque y `lastLocation`
  NULL generaba eventos inútiles (2 de 3 sin coords).
- Radios marcadas ahora: «Coche Temporal» y «Coche Pequeño» (MACs omitidas por privacidad).
  La app NO está aún en la whitelist deviceidle visible por adb (comprobar tras el ajuste
  manual del usuario).

## Pendiente para sesiones futuras (ver `TODO.md`)

**La v0.3.3 está commiteada (código, docs y APK) e INSTALADA en el BL8800 con datos (ver
«Verificación de v0.3.3»: recientes ✅, servicio ✅, diálogo ✅, PRUEBAS GPS CON DESCONEXIÓN REAL
✅ con pantalla encendida y dormida). El «Sin posición» histórico quedaba arreglado con el permiso
«siempre permitido» (la ROM lo concedió con un selector propio de 4 opciones; la fila de
«Comprobar» lo vigila).**
La 0.3.1 quedó instalada y pusheada (`1562c1b`, main) con la BD limpia (solo eventos reales
4-8; el evento de prueba id 9 se purgó). Pendiente del usuario:
1. ✅~~Prueba GPS de la 0.3.2~~ HECHA en v0.3.3 (tanda 1/2/3 arriba).
   ~~Sigue pendiente la prueba REAL de la reconciliación en el coche (TODO §4): conectar radio
   marcada → deslizar recientes → bajar del coche → reabrir con pantalla desbloqueada → aviso de
   desconexión aproximada. Y la prueba de la v0.3.0 que sigue abierta (bajar del coche sin
   deslizar → evento con coords + notificación Maps).~~ **DESCARTADAS (2026-11-24, decisión del
   usuario)**: con `excludeFromRecents` (v0.3.2) la app NO aparece en recientes, así que el
   escenario «deslizar → force-stop → reabrir» ya no es alcanzable por UI; la grabación real con
   coords quedó probada en la tanda v0.3.3 (ids 23/24) y la notificación del canal `result` se
   verificó publicada en vivo en v0.3.1 (id 9); la reconciliación (para force-stops externos,
   p. ej. killer de la ROM) está verificada por adb. La rama no probada en
   mesa («radio sigue conectada → no inventar» / foto `null`) quedó cubierta de hecho en las
   tandas de v0.3.3: los auriculares marcados (78:83) estuvieron conectados con marcas activas y
   ningún relanzamiento generó eventos fantasma — solo aparecieron los de las desconexiones reales
   (ids 23/24). No hace falta coche.
2. (nuevo) Si el usuario quiere más precisión en el test de pantalla dormida: la posición por
   red en sueño dio 100 m (el sistema no pudo leer cell info); en el coche real (móvil recién
   bajado, red despierta) se espera mejor. No tocar el código salvo evidencia nueva.
3. ✅ Whitelist deviceidle RESTAURADA por el usuario (2026-11-18, verificado por adb:
   `user,com.juanca.wheremycar,10602` en `dumpsys deviceidle whitelist`).
4. El usuario puede desinstalar Android Studio (SDK/adb/JDK independientes del snap); solo pierde
   la opción 5 de `setup-android-sdk.sh`.

1. ✅ Bola verde de radio conectada + reordenar lista (TODO §1) — **VERIFICADO EN VIVO por el
   usuario (2026-11-24)** con radio real conectada/desconectada.
2. Google Play (TODO §2): **HECHO en v0.4.0** — firma de subida (`keys/upload-keystore.jks` +
   `keystore.properties`, gitignorados), AAB firmado y verificado (`app-release.aab`,
   `bundletool validate` OK 2026-11-25), bump 10/0.4.0, icono 512 + feature graphic (`art/play/`),
   `PLAY_LISTING.md` con textos ES/EN, Data safety y justificación de permisos.
   **GUÍA DEFINITIVA DEL PROCESO 2026: `PLAY_GUIDE.md`** (investigada 2026-11-25 con fuentes
   oficiales + comunidad). Puntos clave que cambian el plan ingenuo «subir y ya»:
   - Cuenta **personal** nueva: US$25 únicos, verificación de identidad (DNI = perfil de pagos),
     **device verification** con la app Play Console móvil (el BL8800 vale: Android 11 sin root),
     email/teléfono verificados, declaración **trader = non-trader**. Nombre legal + domicilio
     se muestran públicamente en cuentas personales.
   - **Producción está DESHABILITADA** hasta completar closed testing con **≥12 testers opt-in
     continuos ≥14 días** y aprobar el cuestionario «Apply for production» (Help 14151465).
     Timeline real: 3-5 semanas.
   - Formularios de permisos sensibles **con vídeo ≤30 s** (ubicación background, FGS
     connectedDevice, minimum-scope de FINE_LOCATION — nuevo, obligatorio 27/01/2027).
   - Data safety: respuesta correcta **«No se recopila»** (on-device no es «collect») —
     `PLAY_LISTING.md` §5 corregido.
   - **HUECO BLOQUEANTE en código**: la política de bg-location exige la política de privacidad
     «en la ficha Y DENTRO de la app»; `strings.xml` no tiene ningún enlace. Cuando el usuario
     aloje la política y dé la URL → añadir enlace en Ayuda + literal «… incluso cuando la app
     está cerrada o no se usa» en `bg_location_message` + bump 11/0.4.1 + `bundleRelease`
     (ver TODO §2 y `PLAY_GUIDE.md` §10). NO subir el AAB v10 a closed sin arreglarlo.
   - ✅ **HUECO CERRADO EN v0.4.1 (2026-12-29)**: enlace a la política **dentro de la app**
     (`tvPrivacy` en Ayuda, `HelpActivity` + `privacy_policy_url` en los 9 locales), literal
     oficial de divulgación prependido a `bg_location_message` (9 locales) y sección PRIVACIDAD
     en `help_text`; bump **versionCode 11 / versionName 0.4.1**. Verificado: `lintRelease`
     0 errores, APK+AAB firmados (SHA-256 `93dbfe…8e97`), versión 11/0.4.1 confirmada en el
     universal.apk que bundletool genera del AAB.
   - ✅ **PAUSA 2026-11-26 CERRADA 2026-12-29**: decisión del usuario — **un solo repo para la
    app** (política + nightlies + lo que venga): `where-s-my-car-` hecho **público**, GitHub
    Pages desde `main`, política servida en **`https://jcmcharro.github.io/where-s-my-car-/`**
    (verificado `curl` 200; el fichero vive en `privacy/index.html`). `privacy_policy_url` y
    los `help_text` de los 9 locales actualizados a esa URL + rebuild (URL única en
    `resources.arsc`). La política vive en `privacy/index.html`; además hay un `index.html`
    idéntico en la raíz del repo para que el root del sitio también la sirva. Email definitivo:
    `wheresmycar.apk@gmail.com`. Detalle en `TODO.md` §2.
   - ⏳ **Idea nueva del usuario (2026-12-29): nightly builds para quien ayude a desarrollar**
     (APKs automáticos en GitHub Releases). Bloqueos a resolver antes de montar el workflow:
     la repo es **privada** (los colaboradores necesitarían acceso) y firmar con la clave de
     subida publica el mismo certificado que verá Play. Alternativa recomendada: **pista
     interna de Play** (≤100 testers, sin revisión, enlace de ópt-in) para probar builds;
     Releases solo para builds dev sin firma de subida.
   - Target 37 cumple el gate de apps nuevas (≥36 desde 31/08/2026).
   **Queda del usuario**: alojar la política (borrador `PLAY_LISTING.md` §4 con su email), crear la
  cuenta, subir a internal/closed y cumplir los 14 días de closed testing.
3. Rango de versiones Android (TODO §3): target **37 HECHO** (v0.4.0: AGP 9.5.2 + Gradle 9.6.0 +
   edge-to-edge con gate ≥35 — VERIFICADO 2026-11-25 en emulador API 35 (AVD `api35`, lanzado
   con `sg kvm`; el AVD `api37` en crash-loop de surfaceflinger, ver «Verificación de v0.4.0»).
   Si se quisiera API 36/37 real: pendiente de imagen 37.x estable o móvil API 37. Y, si se
   quiere, bajar `minSdk` (26/24) con su matriz de pruebas.

## Contexto OMP (sin cambios)

- Preferencias TUI persistidas: `composer.tokenRate`, `display.showTokenUsage`,
  `statusLine.compactThinkingLevel: false`.
- Chime fin de turno: `~/.omp/agent/turn-end.wav` + hook `hooks/post/turn-end-chime.js`.
- Telegram: bot @claude_casaha_bot → grupo "Local-LLM" (`chat_id -5398022560`), hook
  `hooks/post/telegram.json`.
- Modelo local: `casa/hf.co/unsloth/Qwen3.8-27B-GGUF:UD-Q4_K_S` (tok/s ~7.78, TTFT ~74 s medido
  2026-11-10; re-medir antes de citar).
- **RECUERDA AL USUARIO**: los hooks se cargan perezosamente → **reiniciar OMP una vez** para
  activar chime + Telegram; confirmar en el primer turno posterior.

## Entorno (actualizado 2026-11-24)

- **JDK: Temurin 21 completo en `~/jdk21`** (descargado de Adoptium; los JRE/JDK del sistema NO
  valen: `java-21-openjdk-amd64` es JRE sin `jlink` y revienta `JdkImageTransform`, y JDK 25 es
  demasiado nuevo para AGP). Fijado en `gradle.properties` con
  `org.gradle.java.home=/home/juanca/jdk21` (en `local.properties` Gradle lo IGNORA). SDK en
  `~/Android/Sdk` (platforms;android-34 **y android-37.0**, build-tools 34.0.0 **y 37.0.0**,
  platform-tools 37.0.1, emulator 37.3.10), fijado en `local.properties` (`sdk.dir`, no
  versionado). Gradle vía wrapper (`~/.gradle/wrapper`, **9.6.0**); AGP **9.5.2** con Kotlin
  integrado y KSP 2.3.14. El `sdkmanager`/`avdmanager` de `cmdline-tools/latest` avisa de «SDK
  XML version 4» (inofensivo); los IDs de platform nuevos son `platforms;android-37.0` (¡NO
  `android-37`!). Tras cambiar de JVM: `./gradlew --stop` (daemon viejo = fallo críptico). En
  este PC la RAM anda apretada (el proceso `strata` de jacse come ~55 GB): builds con
  `--no-daemon`, emulador con `-memory 2048` si hay que usarlo.
- El shell de la herramienta `bash` no persiste vars: cada comando java/gradle/adb DEBE empezar:
  `export JAVA_HOME="$HOME/juanca/jdk21" ANDROID_HOME="$HOME/Android/Sdk"; export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"`
- **adb: usar SIEMPRE `adb` a secas (puerto 5037)** — en este PC hay un servidor adb (el del snap
  de Android Studio) escuchando en 5037 y es ÉL quien ve el BL8800; un servidor propio en otro
  puerto (p. ej. `ANDROID_ADB_SERVER_PORT=5038`) no ve NINGÚN dispositivo (el otro se queda el
  USB). Si `adb devices` responde «protocol fault», es servidor viejo: `adb kill-server &&
  adb start-server`. El BL8800 real es **BL8800Pro** (Android 11/API 30). Si el PC no enumera el
  teléfono en `lsusb`, el problema es físico (cable/puertos malos del conector — problema
  crónico del usuario).
- Dispositivo: BL8800 (Blackview, Android 11/API 30, serial `BL8800PE…03011`), GMS + Maps
  nativo instalados. El USB a veces cae (el teléfono se desconecta): `adb wait-for-device` +
  reintento; NO `adb reboot` (deja el patrón por delante); NUNCA force-stop de systemui; para
  quitar el flag de force-stop y relanzar:
  `adb shell monkey -p com.juanca.wheremycar -c android.intent.category.LAUNCHER 1`.
  ⚠️ Test de reconciliación: desbloquear pantalla ANTES de reabrir (dormida la activity no corre
  `onStart` y el test miente). ⚠️ `install -r` entre máquinas con `debug.keystore` distinto da
  `INSTALL_FAILED_UPDATE_INCOMPATIBLE` → respaldar BD+prefs, uninstall, install, restaurar.
- Android Studio (snap) sigue instalado; su JBR y su SDK embebido NO se usan (el SDK útil es
  `~/Android/Sdk`, ya sin el snap del medio). Puede desinstalarse sin romper este proyecto (el
  script `setup-android-sdk.sh` conserva la ruta manual); único coste: perder la opción de extraer
  adb del snap (opción 5 del script).

## Notas de depuración (adb) — sigue vigente lo de 0.2.0

- Dumps de UI: `uiautomator dump` + `pull` (ojo: si el usuario usa otra app, el dump muestra ESA
  app; el diálogo de batería solo aparece la primera vez).
- Inyectar eventos de prueba en la DB (WAL: copiar `.db` + `-wal`, borrar `-shm` local, editar
  con python3 sqlite3, push (app parada) + `run-as cp`. Tabla
  `disconnection_events(id, radioAddress, latitude, longitude, timestamp ms, recovered 0/1)`;
  `marked_radios(id, name, address)`. DB: `databases/wheresmycar.db`. Para PURGAR un evento de
  prueba: `am force-stop` → copiar SOLO el `.db` (el WAL se ignora/borra en el dispositivo antes)
  → `DELETE` en python3 → push → relanzar con `monkey`.
- Logs: `adb logcat -d -v time | grep -iE "wheremycar|AndroidRuntime"`; servicio:
  `dumpsys activity services com.juanca.wheremycar`; notifs:
  `dumpsys notification --noredact | grep -iA3 wheremycar`; batería: `dumpsys deviceidle | grep -i wheremycar`.
- `adb shell input text` sin espacios directos (usar `\ ` o keyevent 62); swipes lentos para
  scroll.
- Dispositivos BT emparejados de interés: 27 en total (nombres/MACs omitidos por privacidad).

## v0.4.3 (2026-12-30) — fix del crash en Android 14+ con instalación nueva

**Síntoma**: la app se cerraba al abrirla en un Samsung A56 (Android 14+) instalada desde la
prueba interna de Play, y se reprodujo en el emulador `api35` con el APK de 0.4.2. En el BL8800
(Android 11) no se veía, y en el emulador no se vio al principio porque la app ya tenía permisos
de antes (`adb install -r` los conserva; `adb install -g los concede todos).

**Causa** (`traza.txt` en `~/omp/fallo-0.4.2/`): `MainActivity.onCreate` llama siempre a
`ParkingWatchService.ensureService()`, antes de pedir permisos. `onStartCommand` hace
`startForeground(..., FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)` y Android 14+ exige tener YA
concedido `BLUETOOTH_CONNECT`:

    SecurityException: Starting FGS with type connectedDevice ... targetSDK=37 requires permissions

**Fix** (5 puntos del encargo, `~/omp/fallo-0.4.2/ENCARGO.md`):
1. `ParkingWatchService.ensureService()`: si `MainActivity.bluetoothListPermissionGranted(context)`
   es falso, vuelve SIN llamar a `startForegroundService` (si se llama y luego no hay
   `startForeground`, Android también cierra la app). Cubre a `MainActivity`, `BootReceiver`,
   `FallbackReceiver` y la fila «servicio» de Comprobar.
2. `onStartCommand`: capturar `SecurityException` en `startForeground` y hacer `stopSelf()` +
   `START_NOT_STICKY`. Cubre que el permiso se retire con el servicio en marcha y el sistema lo
   relance (START_STICKY).
3. `permissionLauncher`: al volver, llamar a `ensureService(this)` para que la vigilancia empiece
   en cuanto se concede el permiso.
4. «Comprobar»: fila nueva para el permiso «Dispositivos cercanos» (`check_bt_connect`, 9 locales)
   que lo pide directamente si falta.
5. `versionCode 13` / `versionName 0.4.3`.

**Red de seguridad extra** (no estaba en el encargo, la añadió el fix): `onCreate` del servicio
también comprueba el permiso y hace `stopSelf()` si falta; `BootReceiver` y `FallbackReceiver`
envuelven `ensureService` en `runCatching` (en Android 14+ el arranque desde background puede ser
denegado con `ForegroundServiceStartNotAllowedException` y un receiver no debe reventar la app).

**Pruebas (emulador `api35`, `adb uninstall` antes y `adb install` sin `-r` ni `-g`)** — todas ✅:
- Instalación limpia y abrir: diálogo de batería, **0 crashes** en `logcat -b crash`.
- **Control**: la 0.4.2 en las mismas condiciones **SÍ revienta** (SecurityException idéntico a
  `traza.txt`) — la prueba estaba mirando bien.
- Denegar todos los permisos («Not now»): la app sigue abierta, se puede cerrar y reabrir.
- Conceder los permisos desde la app (diálogos del sistema): el servicio arranca con la
  notificación fija (`isForeground=true`, canal `watch`) con una radio en la BD.
- Quitar el permiso (`pm revoke … BLUETOOTH_CONNECT`) con el servicio en marcha y reabrir:
  **0 crashes**; el sistema relanza el servicio (START_STICKY) y se auto-detiene limpiamente.
- Reconceder el permiso: el servicio vuelve a arrancar con la radio de la BD.

**Verificación de build**: `lintRelease` 0 errores (35 warnings), `versionCode='13'`,
`versionName='0.4.3'`, firma SHA-256 `93dbfe…8e97` (clave de subida), **sin** `debuggable` en el
manifest. Artefactos en `para-enviar/`: `wheres-my-car-0.4.3.apk` (sha256 `1ac98c6d…`) y
`wheres-my-car-0.4.3.aab` (`1dbae80e…`).

**Nota de testing**: para escribir la BD del dispositivo (restaurar radios) hizo falta una build
`isDebuggable = true` temporal (la release no permite `run-as`); se revertió antes del build
final y se verificó que el manifest del APK final no lleva `debuggable`.
