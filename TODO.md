# ToDo — "Where's my car!" (próximas sesiones)

## 0. Revisar capturas y `HANDOFF.md` antes de publicar — ✅ RESUELTO (2026-12-30)
- El usuario pidió anotar que hay que **revisar las capturas de Play y `HANDOFF.md`**: el
  `HANDOFF.md` público llevaba el **número de serie** del BL8800 Pro (redactado a
  `BL8800PE…03011` el 2026-12-29 en las dos apariciones). Verificar que no quede ningún
  identificador personal (serie, IMEI, MACs reales, coordenadas) en capturas ni docs.
- ✅ **Resuelto (2026-12-30)**: la app está **publicada en Play Store** (el usuario la subió
  siguiendo las instrucciones de otro agente). El `HANDOFF.md` quedó redactado y las capturas
  de `art/play/` revisadas (sin metadatos personales).

> Creado 2026-11-10; actualizado 2026-11-24. La app actual es la **0.4.0** (versionCode 10,
> Android 17/API 37 — ver §2/§3 y `HANDOFF.md`); arquitectura y evidencia de verificación en
> `HANDOFF.md`. Estas tareas son lo que queda **por desarrollar**, NO cambios pendientes de la
> versión actual. El 2026-11-24 se descartaron (decisión del usuario) las pruebas «reales en el
> coche» de §4/§5/§6: con `excludeFromRecents` la app ya no aparece en recientes y ese escenario
> no es alcanzable; lo verificable de esos flujos quedó probado en vivo con desconexión real
> (v0.3.3, ids 23/24) y por adb (v0.3.1, reconciliación).

## 1. Bola verde = radio conectada + reordenar la lista por conexión — ✅ HECHO (2026-11-15)
- En la lista principal de radios (`MainActivity`), dibujar una **bola/indicador verde** junto a
  la radio que **esté conectada en ese momento** (ACL conectada).
- Si hay más de una radio marcada, la que tenga la bola verde (la conectada) debe ir **arriba en
  la lista** (reordenar dinámicamente, no solo pintar).
Implementado:
- **Estado en vivo**: `MainViewModel.connected: StateFlow<Set<String>>` (direcciones MAC);
  `MainActivity` registra `ACTION_ACL_CONNECTED/DISCONNECTED` dinámicamente en `onStart`
  (baja en `onStop`; `RECEIVER_EXPORTED`; coexiste con el receiver del servicio: broadcast
  protegido multireceptor). Solo con la pantalla visible: la vigilancia permanente ya es del
  servicio (tarea 4).
- **Snapshot al entrar** (`bluetooth/ConnectionStatus.kt`): perfiles A2DP + HEADSET vía
  `getProfileProxy` con `CompletableDeferred` + timeout 2 s (misma fuente que
  `ParkingWatchService.checkInitialConnection`). **Solo suma** (perfil desconectado ≠ ACL
  caído); apagar es exclusivamente `ACTION_ACL_DISCONNECTED`. Sin permiso de Bluetooth → set
  vacío y bola apagada (el permiso cubre también la consulta de estado, ramas ≤30 y ≥31).
- **Orden dinámico**: en `MainActivity` se `combine(radios, connected)` y se ordena estable
  `compareByDescending { address in connected }` → conectada arriba, resto conserva el orden
  de Room. Tap y long-press intactos.
- **UI**: punto verde (`dotConnected`, 12 dp, `@drawable/dot_connected` oval,
  `@color/connected_dot` #4CAF50) junto al nombre en `item_radio.xml`; el adapter lo pinta
  VISIBLE/GONE según el set. Ayuda actualizada.
- Compilado con `assembleDebug` ✅. ~~⏳ Pendiente prueba visual en el BL8800 (conectado por
  USB): radio conectada → bola + arriba; apagar el BT del coche → sin bola y reordena;
  reconectar → vuelve arriba.~~ **VERIFICADO EN VIVO por el usuario (2026-11-24)**: la bola
  verde y el reordenado funcionan con radio real conectada/desconectada.

## 2. Publicar en Google Play — ✅ PUBLICADA (2026-12-30, el usuario la subió a Play Store)
- **Seguimiento en paralelo en el issue #1** (2026-11-25): https://github.com/jcmcharro/where-s-my-car-/issues/1
- ✅ **La app está publicada en Play Store** (2026-12-30): el usuario la subió siguiendo las
  instrucciones de otro agente. La build subida es la **0.4.2** (versionCode 12), firmada con
  la clave de subida `93dbfe…8e97`; el AAB estaba en `para-enviar/wheres-my-car-0.4.2.aab`.
- ✅ **v0.4.3 (versionCode 13) SUBIDA A PLAY (2026-12-30)**: fix del crash en Android 14+
  (`SecurityException` al arrancar el FGS `connectedDevice` sin `BLUETOOTH_CONNECT`; la 0.4.2
  crasheaba en instalación nueva — Samsung A56 y emulador api35). El usuario la subió a Play
  Console y la envió a los testers. AAB: `para-enviar/wheres-my-car-0.4.3.aab` (firma
  `93dbfe…8e97`); detalles y pruebas en `HANDOFF.md` §v0.4.3.
- ✅ **Firma release**: keystore de subida `keys/upload-keystore.jks` (alias `upload`, RSA 2048,
  30 años) + `keystore.properties` con la contraseña; **ambos gitignorados, NUNCA versionar ni
  perder** (si se pierde, Play App Signing no deja sustituir la upload key sin recuperar cuenta).
  `signingConfigs.release` se aplica solo si existe `keystore.properties` (sin él, release
  compila sin firmar). ⚠️ `storeFile` con `rootProject.file(...)` (si no, busca en `app/`).
- ✅ **App Bundle**: `bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`, firmado
  con la upload key (firma en `META-INF/UPLOAD.*`; verificar con bundletool, NO con apksigner).
- ✅ `versionCode` / `versionName`: **11 / 0.4.1** (2026-12-29: enlace a la política in-app +
  literal de divulgación + aviso de bg-location ANTES del permiso; ver §2 y `HANDOFF.md`).
- ✅ Material: icono 512 `art/play/storeicon_512.png`, feature graphic
  `art/play/feature_graphic_1024x500.png`, textos ES/EN + Data safety + justificación de
  permisos + borrador de política en **`PLAY_LISTING.md`**.
- ⏳ **Copia de recuperación de la clave de subida** (2026-11-25): hoy `keys/upload-keystore.jks` y
  `keystore.properties` SOLO existen en el servidor. Guion `scripts/copia_clave_play.sh` del repo
  local-llm, en el framework (terminal aparte, pide passphrase): 1 crear `.tar.gpg`, 2 comprobar
  que se descifra, 3 comparar el adjunto descargado del gestor. Una ficha: passphrase + adjunto.
  Seguimiento también en el issue #1.
- ✅ **Capturas de la 0.4.0 TOMADAS en el BL8800 Pro (2026-11-25)**: `art/play/screenshot_main.png`,
  `art/play/screenshot_check.png`, `art/play/screenshot_help.png` (1080×2408). Sustituyen a las
  viejas de 0.3.6 (`art/live_*.png`).
- ⏳ **Del usuario (Play Console)**: ver **`PLAY_GUIDE.md`** (guía definitiva 2026: cuenta US$25
  únicos + verificaciones de identidad/dispositivo/trader, closed testing con **≥12 testers
  durante ≥14 días** antes de Producción, declaraciones de permisos con vídeo ≤30 s). Su parte
  YA: **alojar la política de privacidad en una URL pública** y reclutar 15-20 testers.
- ✅ **v0.4.1 (versionCode 11) HECHA 2026-12-29 — fix del hueco de la política in-app**:
  - `privacy/index.html`: política bilingüe ES+EN redactada (borrador de `PLAY_LISTING.md` §4).
  - **Enlace dentro de la app** (Help 9799150 exige política «en la ficha Y dentro de la app»):
    nueva `tvPrivacy` bajo el ScrollView de **Ayuda** (`layout/activity_help.xml`, `autoLink="web"`
    + click explícito → intent `ACTION_VIEW`) en `HelpActivity.kt`; string `privacy_policy_url`
    (`translatable="false"`) + `privacy_policy_title` en los **9** ficheros `values*/strings.xml`.
  - **Literal oficial de divulgación** prependido a `bg_location_message` en los 9 locales:
    «recoge datos de ubicación para guardar dónde aparcaste, **incluso cuando la app está
    cerrada o no se está usando**» (+ sección PRIVACIDAD al final de `help_text`).
  - Bump `versionCode 10→11` / `versionName 0.4.0→0.4.1` en `app/build.gradle.kts`.
  - Verificado: `lintRelease` **0 errores** (arreglado `MissingTranslation` de
    `privacy_policy_title` en árabe), APK+AAB firmados con la clave de subida
    (SHA-256 `93dbfe…8e97`), `versionCode='11' versionName='0.4.1'` en el APK **y** en el
    universal.apk generado del AAB con bundletool, `bundletool validate` sin errores,
    `tvPrivacy`+`autoLink` presentes en el layout compilado del APK.
  - ✅ **ENLACE PUBLICADO 2026-12-29 (decisión del usuario)**: todo en el repo de la app
    (`where-s-my-car-`, hecho **público** para colaboradores + nightly builds + política en un
    solo repo): política en `privacy/index.html` servida por GitHub Pages desde `main`, URL
    **`https://jcmcharro.github.io/where-s-my-car-/`** (verificado `curl` 200). La
    string `privacy_policy_url` del código y los `help_text` de los 9 locales apuntan a esa URL
    → **rebuild hecho** (v0.4.1, versionCode 11; URL única en `resources.arsc` del APK/AAB).
    Email definitivo: `wheresmycar.apk@gmail.com`. ⚠️ La repo es pública → el código fuente es
    visible. Ver `PLAY_GUIDE.md` §10.
- ✅ **Nightly builds para colaboradores — MONTADO 2026-12-29** (propuesta del usuario):
  workflow `.github/workflows/nightly.yml`: a las **03:30 UTC** (o a mano con *Run workflow*)
  compila `main` con `-Pnightly=YYYYMMDD` → `versionName 0.4.1-nightly.YYYYMMDD` (**versionCode
  11 fijo**, para que una futura 12 de Play se pueda instalar encima) y publica el APK firmado
  en la release rodante **prerelease «nightly»** de la repo. Verificado localmente: la
  property cambia el versionName y el AAB de subida sigue saliendo `0.4.1` sin ella.
  **Falta para que funcione** (solo el usuario): crear 4 secretos en Settings → Secrets and
  variables → Actions: `WMC_KEYSTORE_BASE64` (`base64 -w0 keys/upload-keystore.jks`),
  `WMC_STORE_PASSWORD`, `WMC_KEY_ALIAS`, `WMC_KEY_PASSWORD`.
  ⚠️ Recordatorio: la repo es **pública** (decisión 2026-12-29: política + nightlies + código
  en un solo repo), así que la release «nightly» es descargable por cualquiera y el APK
  nightly lleva la **misma clave de subida** que Play. Para sideload de colaboradores rinde;
  si en algún momento molesta, se puede firmar con otra clave. Alternativa «limpia» para
  testers de verdad: **pista interna de Play** (≤100 testers, sin revisión de Google, enlace
  de ópt-in) — encaja cuando se monte closed testing (§ Play).
- ⚠️ Data safety: la respuesta correcta es **«No se recopila»** (definición oficial: collect =
  transmitir fuera del dispositivo; todo en esta app es on-device) — `PLAY_LISTING.md` §5 ya
  corregido (2026-11-25).
- ✅ Verificación en vivo de la 0.4.0 en el BL8800 Pro (2026-11-25): ver `HANDOFF.md`
  «Verificación de v0.4.0». Regresión UI/datos OK; la rama edge-to-edge (API 35+) sigue
  pendiente de un móvil/emulador 35+ (no bloquea la subida: el BL8800 API 30 es el objetivo).

## 3. Preparar la app para otras versiones de Android — 🔶 target 37 HECHO (v0.4.0), quedan minSdk y pruebas
- ✅ **Directiva 2026-11-15**: primera publicable con **Android 17 (API 37)** — cumplido en
  **v0.4.0**: `compileSdk = targetSdk = 37` con AGP 9.5.2 + Gradle 9.6.0 + platform
  `android-37.0` + build-tools 37.0.0 (detalle en `HANDOFF.md` → arquitectura v0.4.0). Edge-to-edge
  obligatorio (target 35+) resuelto en `ui/SystemBars.kt` (padding de insets **solo en API 35+**,
  para no tocar el diseño del BL8800/API 30). Resto de comportamiento 35/36/37 auditado: nada que
  tocar (PendingIntents `FLAG_IMMUTABLE`, receivers exportados bien, FGS `connectedDevice` con
  tipo en 34+, sin BAL/reflection/SMS/native).
- ✅ `minSdk = 30` se mantiene tal cual (decisión: la primera publicable es la del BL8800; Play no
  lo restringe).
- ✅ **Prueba en vivo de la 0.4.0**: HECHA en el BL8800 Pro (2026-11-25; regresión UI/datos y
  «Comprobar» 6/6) **y edge-to-edge en API 35 verificado el 2026-11-25 en el emulador** (KVM
  habilitado: `jacse` metió a `juanca` en el grupo `kvm`; lanzar con `sg kvm`). **El AVD `api37`
  está ROTO** (imagen 37 crash-loop de surfaceflinger, bug 546200928) — usar **`api35`**
  (imagen `system-images;android-35;google_apis;x86_64`). Detalle en `HANDOFF.md`
  «Edge-to-edge verificado en emulador API 35». API 36/37 reales quedarían solo si se quisieran
  para más (el gate de insets es ≥35; no bloquea la subida).
- ⏳ **Bajar `minSdk`** (p. ej. 26 u 24) para cubrir Android 8/9/10: sigue aplazado (revisar APIs
  usadas: FusedLocationProviderClient GMS, Room, coroutines; el permiso BT ya está versionado).
- ⏳ **Matriz de pruebas**: al menos 1 dispositivo por rango (API 24/26/30/31/33/34/37) si se abre
  el rango.

## 4. NO perder desconexiones con la app cerrada — ✅ HECHO (2026-11-15, v0.3.0)
Implementado (ver `HANDOFF.md` → arquitectura 0.3.0):
- `ParkingWatchService` (foreground `connectedDevice`, notificación permanente canal
  `watch`/`IMPORTANCE_LOW`) con receivers `ACTION_ACL_CONNECTED/DISCONNECTED` registrados
  dinámicamente dentro del servicio; `START_STICKY`; se auto-para solo si no quedan radios
  marcadas. Arranque desde `MainActivity`, `BootReceiver` (BOOT/MY_PACKAGE_REPLACED) y
  `FallbackReceiver` (manifest, red de seguridad con desduplicado por `ParkingWatchService.running`).
- GPS fiable en `ParkingRecorder`: acepta `lastLocation` si <10 min; si no, fix forzada
  `getCurrentLocation(PRIORITY_HIGH_ACCURACY)` con timeout 20 s; fallback la posición vieja
  antes de NULL → elimina en la práctica los eventos sin coordenadas.
- Diálogo de una sola vez (prefs) con acceso directo a «Ajustes → Batería»
  (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`); el usuario ya puso la app **sin
  restricción** (confirmado por adb el 2026-11-18: `user,com.juanca.wheremycar,10602` en
  `dumpsys deviceidle whitelist`).
- Permisos declarados: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`,
  `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS` (se pide en runtime en API 33+).
- ~~⏳ Falta: prueba real coche-abajo por el usuario (conectar/desconectar radio marcada →
  verificar evento con coords + notificación).~~ **DESCARTADA (2026-11-24)**: la grabación de
  desconexión real con coords + notificación ya quedó probada EN VIVO en la tanda de v0.3.3
  (eventos id 23 y 24, con pantalla encendida y dormida — ver `HANDOFF.md`), y el escenario
  force-stop ya NO es alcanzable por UI: `android:excludeFromRecents="true"` (v0.3.2) oculta la
  task del launcher Blackview, así que nadie puede deslizar la app. La reconciliación queda como
  red de seguridad para force-stops externos (ajustes de sistema, killer de la ROM) y ya está
  verificada por adb.
- **Auditoría 2026-11-15 21:41 (desconexión del Coche Pequeño a las 21:24:28): NO se guardó.**
  Causa: a las 21:21:39 el launcher (`com.blackview.launcher`, pid 2311 → el usuario deslizó la
  app del historial) hizo `Force stopping`; **force-stop desactiva el `FallbackReceiver` de
  manifiesto** (flag `stopped`) y Android no despierta a la app para el ACL → la desconexión de
  las 21:24:28 se perdió (BD: último evento 10:44; el servicio resucitó a las 21:24:36 solo
  porque el usuario volvió a abrir la app). La whitelist de batería está OK
  (`dumpsys deviceidle whitelist` contiene la app); **en Blackview/NPOS deslizar de recientes
  mata la app y desactiva el receiver: hay que dejarla en recientes o reabrir la app tras
  deslizarla.** Reforzado el aviso en `help_text`. Comprobado además: con la app VIVA el
  servicio recibe sus ACL (notificación viva, `numPostedByApp` sube).
  **CORREGIDO en v0.3.1 (2026-11-17) con reconciliación on-launch** (disección en `HANDOFF.md`,
  «Arquitectura de reconciliación»): al reabrir la app se comparan las marcas de conexión
  (`ConnectionMarks`, prefs) con los dispositivos conectados AHORA; si una radio marcada se
  desconectó sin que nada se guardara, se inserta un evento APROXIMADO (`recovered=1`, hora de la
  última conexión confirmada, sin posición — un GPS tardío mentiría) y suena la notificación con
  texto propio. Verificado por adb: escenario force-stop + marca huérfana → evento recuperado,
  marca consumida, reabrir no duplica (evidencia en `HANDOFF.md`, «Verificación de v0.3.1»).
  ⚠️ El reinstaló de 0.3.1 borró la whitelist deviceidle: el usuario debe volver a poner «sin
  restricción» (hecho y verificado por adb el 2026-11-18). ~~**Queda la prueba real en el
  coche** (desconexión de verdad + reabrir con pantalla desbloqueada).~~ **DESCARTADA
  (2026-11-24)**: con `excludeFromRecents` (v0.3.2) la app ya no aparece en recientes, así que
  el «deslizar → force-stop → reabrir» ya no es un escenario que el usuario pueda provocar; la
  reconciliación queda solo para force-stops externos (ajustes, killer de la ROM) y esa rama ya
  está verificada por adb con marca huérfana inyectada.
  Idea futura (no empezar): testear en Blackview el ajuste «permitir actividad en segundo
  plano»/candado en recientes; avisar al reconectar con otra radio de la recuperación.

## 5. Notificación "nueva ubicación guardada" → abre Google Maps — ✅ HECHO (2026-11-15, v0.3.0)
- `ParkingNotifications.showSaved` en canal `result` (`IMPORTANCE_DEFAULT`, sonido,
  `setAutoCancel`, id = id del evento): título «Ubicación del coche guardada» con BigText.
- Tap → `LocationMaps.pendingIntent` (geo: con `setPackage` Maps + fallback web) abre Maps
  directamente con el marcador; sin coordenadas → `LocationsActivity` de la radio (explica
  el caso «sin posición»).
- `POST_NOTIFICATIONS` añadido a los permisos de runtime en API 33+ (en el BL8800, API 30,
  no aplica). ~~⏳ Pendiente de prueba real junto con la de la tarea 4.~~ **CERRADA
  (2026-11-24)**: la notificación del canal `result` se vio publicada EN VIVO en la verificación
  de v0.3.1 (evento recuperado id 9: notificación importance 3) y el tap de la notificación →
  Maps ya estaba probado en los flujos de la 0.2.x; la rama que la dispara (guardar evento con
  coords al desconectar) quedó probada con desconexión real en v0.3.3 (ids 23/24). No requiere
  coche.

## 6. Fiabilidad del GPS y endurecimiento contra el killer — ✅ HECHO (2026-11-22, v0.3.2 + v0.3.3)
- **GPS**: sustituido el one-shot *fused* de Play Services por `location/CurrentLocationProvider.kt`
  (`LocationManager` puro: todos los proveedores, solo lecturas nuevas, `PARTIAL_WAKE_LOCK` para
  que el CPU no se duerma con la pantalla apagada, early-exit a ≤25 m, timeout 20 s y
  last-known <30 min; log tag `LocationProvider`). Fuera `play-services-location` y
  `kotlinx-coroutines-play-services` del `build.gradle`.
- **Causa raíz del «Sin posición» (v0.3.3)**: el sistema negaba TODAS las entregas de ubicación a
  la app en segundo plano (appops `rejectTime` en cada petición; fixes frescos del sistema, cero
  entregas al listener). Arreglado con `ACCESS_BACKGROUND_LOCATION` + diálogo one-shot + fila en
  «Comprobar» + regla `passive` (ver `HANDOFF.md` «Arquitectura v0.3.3»).
- **Pruebas GPS con desconexión REAL (auriculares apagados, 2026-11-22)**: ✅ pantalla encendida
  (evento id 23, coords, hAcc 19,7 m) y ✅ **pantalla dormida 40 s antes** (evento id 24, coords,
  hAcc 100 m — el sistema degrada la precisión en sueño pero la posición es correcta). Evidencia
  completa en «Verificación de v0.3.3».
- **Fuera de recientes**: `android:excludeFromRecents="true"` en `MainActivity` — VERIFICADO en el
  launcher Blackview (`isExcluded=true`, captura `/tmp/recents.png`), el icono relanza y el
  servicio es independiente.
- **«Comprobar»**: botón en la cabecera → diálogo con estado vivo (✅/❌) de exención de batería,
  localización del teléfono, permiso de ubicación (primer plano), permiso «siempre permitido»,
  notificaciones y servicio; cada ítem abre la pantalla exacta de Ajustes. VERIFICADO en pantalla.
- ~~⏳ Pendiente: prueba REAL en el coche con la radio Opel Astra (TODO §4: reconciliación
  «te has bajado» + evento con coords + notificación Maps).~~ **DESCARTADA (2026-11-24)**: el
  evento con coords + notificación ya probado con desconexión real en la tanda v0.3.3 (ids 23/24)
  y la reconciliación por force-stop verificada por adb; además, con `excludeFromRecents` la app
  no aparece en recientes, así que el escenario «deslizar → reabrir» ya no existe para el usuario.

## 7. Cabecera: nombre horizontal + arte «dónde aparqué» — ✅ HECHO (2026-11-22, instalada sobre 0.3.3)
- El título se veía «en vertical» (56 px de ancho: los 3 botones se comían el `weight` del
  TextView). Solución: ilustración de cabecera completa (bosque + coche lateral + dueño con
  interrogación pensada) con el nombre TIZADO en horizontal dentro del drawable
  (`header_banner.xml`, generador `art/gen_banners.py`; 4 estilos en `art/banner_*.{svg,jpg}`,
  elegido el D retro-póster). Botones en segunda fila. Ver `HANDOFF.md` «Arquitectura v0.3.4».
- **Icono de launcher (elegido E2, mismo estilo)**: adaptive-icon con la escena D destilada
  (sol coral, bosque, coche + dueño diminuto + bocanube con ?) + capa `<monochrome>` (el ? hueco
  por evenOdd) y fondo crema `#F5EAD2`. Core en zona segura (r_max 33 ≤ 34 medido). Previews
  E1/E2 y mocks de recorte en `art/icon_*`. ⏳ El launcher cacheea el icono: si no se ve, refrescar
  launcher o deslizar la app. ~~La notificación sigue con el icono de sistema~~ → hecho en §8.
- Bump hecho: 0.3.4 / versionCode 7, instalado (`versionCode=7` verificado por adb).

## 8. Opciones unificado + idioma in-app + icono de notificación + dueño por piezas — ✅ HECHO (2026-11-22, v0.3.5)

- **Botón único «Opciones»** en la cabecera (engranaje + texto) con diálogo de lista (ListView
  propio, patrón dialog_check): Comprobar / Añadir radio / Idioma / Ayuda. `btnCheck`/`btnHelp`/
  `btnAdd` fuera del layout. Verificado en vivo bounds `btnOptions [653,348][1056,492]`.
- **Idioma in-app**: `LanguageDialog.kt` (single-choice: 8 endónimos + «Idioma del sistema») sobre
  `AppCompatDelegate.setApplicationLocales`; traducciones completas en `values-{en,fr,de,pt,zh,ar,ru}`
  (help_text incluido, ~2.000 palabras cada uno); `xml/locales_config.xml`, `supportsRtl`, backport
  `autoStoreLocales` (BL8800 = API 30 < 33). Probado EN VIVO: inglés instantáneo con recreación
  (textos del dump en inglés) y árabe con RTL espejado; restaurado a sistema al terminar.
  Limitación conocida aceptada: los nombres de canales ya creados no se renombran al cambiar idioma.
- **Icono de notificación propio**: `ic_stat_car.xml` generado (`notif_prims()`: coche+ruedas
  silueta + bocanube con ? hueco evenOdd); `setSmallIcon(R.drawable.ic_stat_car)` en las dos
  notificaciones. Confirmado en `dumpsys notification`: `icon=… id=0x7f07009f = drawable/ic_stat_car`.
- **Dueño multicolor en el banner**: `owner(person)` por piezas con contorno (cara+piel, pelo,
  chaqueta, mangas+manos, pantalón, zapatos; pose de pensar con mano a la barbilla). Firma de
  color en vivo sobre la cabecera: chaqueta 15.2%, pantalón 4.2%, piel 2.2%, pelo 0.4%. El icono
  E2 del launcher conserva el dueño MONOCROMO (a 8dp el detalle es ilegible). `build()` ahora toma
  `person=dict(skin,hair,jacket,pants,shoe)`; paletas `PERSON_A/B/C/D`.
- Bump hecho: **0.3.5 / versionCode 8** (aprobado por el usuario), instalado y verificado.

## 9. Fotos de cada coche (miniatura + vista grande, cambiar/borrar) — ✅ HECHO (2026-11-22, v0.3.6)

- **Miniatura a la derecha de la tarjeta** (56dp, `ivPhoto`, marco `photo_frame` redondeado): si la
  radio tiene foto se ve su thumbnail; si no, **cochecito de un color distinto por radio**
  (`ic_car_flat` negro generado + tinte `SRC_IN` con la paleta `car_color_0..9` indexada por id →
  `CarColors.kt`). Tap → `PhotoViewActivity` (foto en grande, `centerInside`).
- **Cámara O galería** desde la vista grande: `TakePicture` + FileProvider (authorities
  `${applicationId}.photos`, `xml/file_paths` con solo `cache-path captures/`) y `GetContent("image/*")`;
  con foto hay además «Borrar la foto» (con confirmación). SIN foto el menú ya ofrece las dos fuentes
  (la primera foto también puede ser de la galería). `<queries>` con `IMAGE_CAPTURE` y
  `GET_CONTENT image/*` (package visibility de API 30).
- **Guardado en ficheros** (no BD): `ParkingPhotos` normaliza a `filesDir/photos/<id>.jpg` (≤1600 px)
  + `<id>_thumb.jpg` (≤160 px), aplica la **orientación EXIF** (exifinterface) y escribe en `.tmp` +
  rename (una importación fallida no destruye la foto anterior). Borrar la radio borra su foto
  (`MainViewModel.removeRadio` → `ParkingPhotos.delete`). `onResume` refresca la miniatura.
- Diálogo de lista unificado: `dialog_options.xml` renombrado a `dialog_list.xml` (id `list`) — lo
  usan Opciones y las acciones de foto, un solo patrón.
- 15 claves `photo_*` + bullet del `help_text` en los 8 idiomas (paridad: 76 claves/locale,
  placeholders y `\n` idénticos). Fix colateral: `gen_banners.py` usaba `hash()` (sembrado por
  proceso) → los banners ya no eran reproducibles; ahora `crc32` del nombre.
- **Verificado EN VIVO (0.3.6/9 instalada)**: miniaturas a la derecha en las 3 tarjetas con 3
  tintes distintos de la paleta; galería importando una imagen de prueba (miniatura + vista grande
  con firma de color correcta); menú de 2 opciones sin foto y de 3 con foto; borrado con
  confirmación dejando `files/photos` vacío y sin restos en cache; **cámara de Blackview de extremo
  a extremo** (6.7 MB → 878 KB reescalado + miniatura; el obturador se disparó por tecla de volumen
  porque no tiene content-desc en la UI). BUG corregido en vivo: `stagingFile` borraba en el getter
  y self-truncaba la importación de galería (log «No se pudo usar la imagen») → getter puro.

## Nota de producto para Play (relacionado con 2 y 4)
- La app **necesita** permisos de ubicación en segundo plano + servicio foreground para
  funcionar: justificarlo en el formulario de Play (caso de uso "guardar la posición del coche al
  bajar del coche") y en la política de privacidad.
