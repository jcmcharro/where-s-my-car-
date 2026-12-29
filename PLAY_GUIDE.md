# Guía definitiva de publicación en Google Play — "Where's my car!"

Escrita 2026-11-25 contra las fuentes oficiales del Help Center de Google (ver §12) y consejos
de comunidades de desarrolladores (r/androiddev, guías de producción 2026). Complementa a
`PLAY_LISTING.md` (textos ya redactados para pegar). El proceso real NO es «subir y ya»: para una
**cuenta personal nueva** hay requisitos de prueba obligatorios — léase la línea de tiempo de §1.

## 1. Línea de tiempo realista (desde cero hasta app pública)

| # | Fase | Quién | Tiempo real |
|---|---|---|---|
| 0 | Preparativos (política alojada, pool de testers, vídeo) | usuario | 1-3 días (en paralelo a todo lo demás) |
| 1 | Cuenta de desarrollador + verificaciones | usuario | 30-60 min + revisión de Google (minutos-días) |
| 2 | Crear la app + fichas + formularios | usuario | 1-2 h (textos ya en `PLAY_LISTING.md`) |
| 3 | Subir el AAB a **internal testing** y revisar pre-launch | usuario | 15 min |
| 4 | Formularios de permisos sensibles (ubicación background, FGS, scope) | usuario | 1-2 h (pide vídeo del §7) |
| 5 | **Closed testing: 12 testers × 14 días continuos** | usuarios externos | 14 días + margen (reclutar 15-20) |
| 6 | Solicitud de acceso a Producción (formulario de 3 partes) | usuario | 1 h + revisión Google ≤7 días |
| 7 | Release de Producción (revisión de Play) | usuario | 1-7 días más |

Total honesto: **~3-5 semanas**. El error típico (hilo r/androiddev, mayo 2026): «pensaba que el
desarrollo era la parte difícil y que después era papeleo» — la parte lenta son los 14 días de
closed testing; empiezan a contar desde que subes el build a closed, NO desde que reclutas.

## 2. Fase 0 — Preparativos ANTES de pagar

1. **Email de contacto** para la app y para la política de privacidad (`PLAY_LISTING.md` §4
   todavía tiene `<EMAIL — añadir antes de publicar>`). Vale cualquier buzón que revises.
2. **Alojar la política de privacidad** en una URL pública (no PDF, página editable solo por ti):
   GitHub Pages (`<usuario>.github.io/wmc-privacy.html`), tu web personal, Notion público… La
   política debe: titularse «Política de privacidad», mencionar la app o tu nombre de
   desarrollador, explicar la privacidad y **mencionar explícitamente el uso de datos de
   ubicación** (requisito para aprobar `ACCESS_BACKGROUND_LOCATION`). Copiar el borrador de
   `PLAY_LISTING.md` §4, completar el email y publicar.
3. **Pool de 15-20 testers** (amigos/familia con Android, NO emuladores, NO tu cuenta): ver §6.
   Empezar ya: el reloj de 14 días es lo que más vale.
4. **Decidir tipo de cuenta** (§3): personal (recomendado para esta app) u organización.
5. Ten a mano: móvil Android físico sin root ≥10 (el BL8800 Pro vale) con la cuenta de Google con
   la que crearás la cuenta, DNI/NIE/pasaporte, tarjeta de crédito/débito.

## 3. Fase 1 — Cuenta de desarrollador ($25 una sola vez)

- **Precio: 25 USD de pago ÚNICO** (no es anual; no hay cuota por app ni por actualización; en
  España la tarjeta ve ~24-26 € según cambio). Fuente: Play Console Help (6112435) + guías 2026.
- **Personal vs Organización**: la personal basta y es mucho más barata de verificar (DNI +
  dispositivo). La organización evita la regla de los 12 testers (solo aplica a cuentas
  **personales** creadas después del 13/11/2023) pero exige D-U-N-S (gratis vía Dun & Bradstreet,
  pero semanas de espera), verificación de web y teléfono público. Para una app gratuita de
  hobby: **personal**. La regla de los 12 testers se aplica **por cada app nueva** que quieras
  llevar a producción, hoy por hoy.
- Pasos en <https://play.google.com/console>: Google account → «Create account» → tipo personal →
  acepta Developer Distribution Agreement → pago $25 (el nombre de la tarjeta debe cuadrar con el
  perfil de Google Payments; se puede crear uno nuevo en el flujo).
- **Verificaciones obligatorias de la cuenta** (Help 10841920 / 14316361 / 10840893):
  1. **Identidad**: documento de identidad oficial (DNI/NIE/pasaporte). Haz la foto ANTES con luz
     uniforme, sin reflejos, cuatro esquinas visibles y legible; los datos deben coincidir
     EXACTAMENTE con el perfil de pagos (nombre y dirección). Es el punto donde más altas se
     atascan los registros.
  2. **Verificación de dispositivo**: instala la app **Play Console (mobile)** en el BL8800,
     escanea el QR, entra con la misma cuenta → «Verify» (<1 min). Requisito: móvil físico no rooteado, Android 10+.
  3. **Email de desarrollador** (se muestra en Google Play) y **teléfono de contacto** (no se
     muestra): ambos con código de 6 dígitos. El teléfono solo se desbloquea tras identidad+
     dispositivo.
  4. **Nombre público de desarrollador**: se muestra en la ficha; puede ser distinto del legal.
     Sugerencia: `Juan Carlos …` o un alias — es lo que verán los usuarios, el legal+domicilio
     también se muestran para cuentas personales (transparencia DSA).
- **Declaración de trader/comerciante** (Help 17594752): se pide al crear la cuenta (las nuevas,
  de inmediato; las existentes tienen hasta el 01/02/2027). App gratuita, sin anuncios, sin IAP,
  hobby personal → **non-trader** (es la definición legal: sin ánimo de lucro comercial).
  Consecuencia: en EEA/UK se mostrará a los consumidores que los derechos de protección al
  consumidor no aplican — normal en apps gratuitas personales. Fingir ser non-trader si no lo
  eres es causa de baneo global; si algún día monetizas, se cambia la declaración. Si fueras
  trader con cuenta personal: teléfono y domicilio publicados en la ficha.
  Nota DMA/DSA: desde el 01/03/2027 Google Play pasa a modelo «marketplace» en EEA/UK y muestra
  «Offered by: tu nombre» en lugar de Google.
- Tras verificar: la Home de Play Console queda en verde. Sin verificación NO se pueden enviar
  apps.

## 4. Fase 2 — Crear la app y fichas (1-2 h, todo en `PLAY_LISTING.md`)

1. **Crear app** → nombre «Where's my car!», gratuita, app (no juego), «producción», idioma
   primario **Español**, luego añadir localizaciones (English, Français, Deutsch, Português,
   中文, العربية, Русский) con los textos de `PLAY_LISTING.md` §1 (la app ya soporta esos idiomas
   in-app; la ficha también debe estar en ellos para posicionar).
2. **Almacén** (Store settings): categoría **Mapas y navegación** (o Viajes y viajes locales),
   descripción corta/larga ES+EN (§1), icono `art/play/storeicon_512.png`, gráfico de cabecera
   `art/play/feature_graphic_1024x500.png`, capturas `art/play/screenshot_{main,check,help}.png`
   (3 del BL8800, hechas con la 0.4.0). ⚠️ El asterisco de «capturas para tablet» es
   **engañoso: no son obligatorias** si no diriges la app a tablets (r/androiddev; no pierdas
   tiempo quitándolo, se quita excluyendo tablets en avanzado o simplemente se sube sin ellas…
   si el Console insiste, sube una cuarta captura de un móvil apaisado, vale).
3. **Contacto de la app**: email de soporte (el del §2), web opcional.
4. **Contenido** (App content):
   - Clasificación de contenido: cuestionario «no» a todo → clasificación para todos los públicos.
   - **Público objetivo: NO dirigida a niños**; excluir 0-17 (app de conductores; el formulario
     de edad la excluye implícitamente). Sin Family policy.
   - Anuncios: ninguno. Compras: ninguna.
   - **Política de privacidad**: pegar la URL del §2.
   - **Trader**: confirmar la del §3 (non-trader).
   - **Declaraciones de permisos sensibles**: ver §5 — aparecerán tras subir el AAB.
5. **Data safety** (Help 10787469) — ⚠️ **CORRECCIÓN importante al borrador de `PLAY_LISTING.md`
   §5**: la definición oficial de «recopilar» es *transmitir datos fuera del dispositivo*. La
   app no tiene red: ubicación, fotos y lista se procesan **solo en el dispositivo** → «On-device
   access/processing does not need to be disclosed as collected». Respuestas correctas:
   - «¿Recopila o comparte la app algún tipo de dato?» → **NO** (nada sale del teléfono; Google
     Maps se abre por intent con los coordenadas elegidas por el usuario = acción iniciada por el
     usuario, exenta).
   - Aunque «No», el formulario se rellena igualmente y sigue exigiendo la URL de privacidad. La
     ficha mostrará «No se comparten datos con terceros» — argumento de venta para una app de
     ubicación.
   - (Internal testing está exenta de Data safety; closed/producción, NO.)

## 5. Fase 3/4 — Subir el AAB y formularios de permisos sensibles

**Orden correcto**: el Console solo muestra los formularios de permisos cuando detecta los
permisos en un artefacto subido. Así que:

1. **Testing interno primero**: crear release en pista **Interna**, subir
   `app/build/outputs/bundle/release/app-release.aab` (versionCode 10, 5,4 MB, validado con
   `bundletool validate` sin errores), aceptar **Play App Signing** (Google custodia la clave de
   firma; nuestra `keys/upload-keystore.jks`, alias `upload`, es solo la de subida — el AAB ya va
   firmado con ella; fingerprint SHA-256 para contrastar en el Console:
   `93:DB:FE:AF:6A:81:C5:AF:40:2F:1F:86:FE:FA:8E:9A:11:DC:9F:E5:C3:1E:F7:6A:9C:1F:65:37:AE:46:8E:97`).
   Añadirte a ti mismo como tester interno (1 email) e instalar desde el enlace en el BL8800 para
   probar la versión de Play con datos limpios (permanente en tu lista interna: los testers
   internos no cuentan para los 12, pero a ti te sirven).
2. Revisar **pre-launch report** (Quality > Pre-launch report) 24 h después: sin errores = OK.
3. Rellenar los **formularios de permisos** (App content → «Start» en cada uno) — es el gate que
   más rechazos produce para nuestra app. Textos largos en `PLAY_LISTING.md` §5; el vídeo es
   obligatorio (§7):
   - **Ubicación en segundo plano** (`ACCESS_BACKGROUND_LOCATION`, Help 9799150): declarar **una
     sola función** (guardar la posición del aparcamiento en el instante de la desconexión
     BT) + explicar por qué es imposible sin background (el usuario ya está lejos del coche,
     pantalla apagada, app cerrada) + **vídeo ≤30 s** + **divulgación prominente in-app** +
     política con mención a ubicación. El diálogo actual de la app (`bg_location_message`, en
     `strings.xml` es la divulgación — ver §10 «tareas de código pendientes» para el literal
     mágico que pide Google.
   - **Foreground Services** (Help 16559646, formulario en <https://goo.gle/play-permission-decl-form>):
     tipo `connectedDevice`, descripción: vigila la conexión BT de las radios marcadas; iniciada
     por el usuario al vincular una radio; perceptible (notificación permanente); el usuario
     puede pararla (desmarcar/borrar la radio); vídeo: el mismo del punto anterior.
   - **Scope mínimo de ubicación** (`ACCESS_FINE_LOCATION`, Help 17033915 — nuevo, formulario
     disponible desde nov-2026, obligatorio 27/01/2027 con auto-extensión 30 días): aplica
     porque target=37. Usar caso «Other» (captura automática de posición ante desconexión BT —
     no es uso transaccional). Justificación: el LocationButton es solo para uso puntual en
     primer plano y la posición debe obtenerse de forma autónoma en segundo plano en el instante
     exacto; COARSE no sirve (un pabellón de parking no se distingue en un área de 3 km²).
4. **App Access**: no hay login → no se piden credenciales.

## 6. Fase 5 — Closed testing: la regla de los 12 testers × 14 días

Fuente oficial: Help 14151465. Sin cumplir esto, la pista **Producción** está deshabilitada en
cuentas personales.

- **La regla exacta**: ≥12 testers **opted-in de forma continua 14 días** en el momento de
  solicitar producción. Si el conteo baja a 11 un día, el reloj se reinicia (artículos 2026 +
  experiencias r/googleplayconsole).
- **Reclutar 15-20** para no ir justos. Cada tester: Google account normal + Android físico real
  (NO emuladores ni cuentas nuevas en batería — el filtro anti-fraude las detecta y pierdes 14
  días; NO compres testers: riesgo de cierre de cuenta).
- **Setup del enlace**: crear lista de email de testers (o un Google Group) en Testing > Closed
  testing, subir el build a closed (los datos de §4 deben estar completos ya), dar «Publish
  changes» y pasar el enlace de ópt-in. ⚠️ **Truco r/androiddev**: tras añadir un Google Group o
  cambiar la lista hay que pulsar **«Publish the changes» en Publishing Overview** — si no, los
  testers no ven la app, aunque hayas guardado.
- **Instrucciones a los testers** (mandarles un WhatsApp/email con checklist): unirse con el
  enlace, instalar **desde Play** (no sideload), abrir la app varios días, vincular una radio
  (cualquier BT vale), probar Opciones/Ayuda/Comprobar, y NO desinstalarse durante 14 días.
  El engagement cuenta: con 12 apalancados sin usarla, Google responde «your app requires more
  testing». Pedir feedback real (formulario Google o hilo de WhatsApp) y **responderlos**.
- **Durante los 14 días**: subir 1-2 builds nuevos a closed (un `versionCode` 11 con mejoras
  menores basadas en feedback demuestra que el test sirvió para algo; en la práctica los casos
  de rechazo citan apps con un único build y «test» vacío). Comprobar el contador de testers en
  la pista cada 2-3 días y sustituir bajas antes del día 13.
- **Aplicar a producción con margen**: el día 15-16, cuando el Dashboard muestre el requisito
  cumplido (los husos horarios muerden). Dashboard → **Apply for production** → 3 secciones
  (sobre tu closed test / sobre la app / sobre preparación): ser específico y con números
  («17 testers, 11 dieron feedback, 3 fixes: …», «el servicio de fondo se verificó en un móvil
  real durante X días»). «Los testers probaron la app y funcionaba» = rechazo casi seguro.
  Revisión: ≤7 días típicos. Si rechazan: repetir con formulario más concreto (es lo habitual
  en el 2º intento).

## 7. El vídeo de las declaraciones (obligatorio, ≤30 s)

Google pide un vídeo que demuestre la función de ubicación en segundo plano: (a) el diálogo de
divulgación, (b) el prompt de permisos del sistema, (c) la función funcionando con la app fuera
de primer plano (notificación «Ubicación guardada» → Maps). Grabarlo con el BL8800 — dos formas:

1. Sin PC: el **Grabador de pantalla** del panel rápido de Android (la ROM del BL8800 lo tiene) y
   se queda en `Movies/`.
2. Con PC (más control del límite de 30 s):

```
adb shell screenrecord --time-limit 30 /sdcard/demo.mp4 &
# (durante esos 30 s en el teléfono: vincular radio → marcar → caminar lejos →
#  desconexión real → notificación "Ubicación guardada" → tocar → se abre Maps)
adb pull /sdcard/demo.mp4 demo.mp4
```

Subirlo como vídeo **unlisted de YouTube** (formato preferido) o MP4 en Google Drive con enlace
de acceso. Grabar 2-3 tomas. Si la app se presenta en inglés en el emulador, mejor grabar en el
BL8800 en español (es la lengua principal de la ficha) y no hay problema: el vídeo refleja el
comportamiento, no el idioma.

## 8. Fase 6 — Producción

1. Track **Producción** (tras la aprobación) → crear release → **subir de nuevo el AAB** (o el
   nuevo de closed testing — Play no mueve builds entre pistas automáticamente).
2. Países: worldwide (o empezar por España+UE; se puede ampliar luego). Dispositivos: por
   defecto (móviles/tablets Android ≥ 30 por minSdk).
3. **Implementación gradual** (staged rollout): empezar al 10-20 % — permite retirar un build con
   problema sin retirar la app.
4. Revisión de Play: la primera vez revisan a fondo permisos sensibles + ficha + Data safety;
   1-7 días. Si piden cambios sobre la declaración de ubicación: los «common violations» están
   descritos en Help 9799150 (declarar UNA función, vídeo verificable, política con mención a
   ubicación, divulgación in-app con el literal oficial).

## 9. Fechas límite de cumplimiento que nos afectan (2026-2027)

| Fecha | Requisito | Situación |
|---|---|---|
| 31/08/2026 | Apps nuevas: targetSdk ≥ **36** (Android 16) | ✅ target=37 |
| nov 2026 | Formulario «Minimum scope» para `ACCESS_FINE_LOCATION` | pendiente (se rellena en su momento; justificación lista en §5) |
| 27/01/2027 | Obligatorio cumplir Minimum Scope (LocationButton o justificación), ext. 30 días | la justificación de §5 la cubre; vigilar Console |
| 01/02/2027 | Declaración trader (cuentas existentes; las nuevas, al crear) | se hace al crear cuenta (§3) |
| 01/03/2027 | Marketplace EEA/UK: se muestra «Offered by: tú» | informativo |

## 10. Tareas pendientes ANTES de subir (bloqueo real)

1. ~~Alojar la política~~ ✅ **PUBLICADA 2026-12-29**: repo de la app hecho **público**
   (decisión del usuario: un solo repo con política + nightlies + código) y GitHub Pages desde
   `main`. URL viva (verificado con `curl`, 200):
   **`https://jcmcharro.github.io/where-s-my-car-/`** (fichero `privacy/index.html`,
   ES+EN, contacto `wheresmycar.apk@gmail.com`; además hay un `index.html` idéntico en la raíz
   del repo para que el root del sitio también sirva la política). La string
   `privacy_policy_url` del código y los `help_text` de los 9 locales apuntan a esa URL →
   **rebuild hecho**.
2. ~~Link a la política DENTRO de la app~~ ✅ **HECHO en v0.4.1 (2026-12-29)**: `tvPrivacy` en
   **Ayuda** (`layout/activity_help.xml` + `HelpActivity.kt`) con `privacy_policy_url` en los
   9 locales, y sección PRIVACIDAD al final de `help_text`. Requisito de la política de
   background location («privacy policy both in your app and on its store listing page»)
   cubierto — URL pública ya viva (punto 1).
3. ~~Literal mágico de divulgación~~ ✅ **HECHO en v0.4.1**: `bg_location_message` empieza
   ahora con «Where's my car! recoge datos de ubicación para guardar dónde aparcaste, **incluso
   cuando la app está cerrada o no se está usando**» (equivalente del literal oficial
   «collects location data … even when the app is closed or not in use»), en los 9 idiomas.
4. **Vídeo** de las declaraciones (§7).
5. **Backup externo** de `keys/upload-keystore.jks` + `keystore.properties` (USB/cifrado): sin
   ellos no se vuelve a firmar; la cuenta de desarrollador + «reset upload key» es el plan B.
6. Reclutar testers (§6) — se puede hacer YA, en paralelo a todo.

**Build para subir: `app/build/outputs/bundle/release/app-release.aab` — v0.4.1, versionCode
11, `bundletool validate` sin errores, firmada con la clave de subida (SHA-256
`93dbfe…8e97`).** El AAB v10 (0.4.0) queda descartado: no lleva el enlace in-app a la política.

## 11. Preguntas frecuentes del proceso

- **¿Los 12 testers valen para todas mis apps?** La regla oficial se enuncia por app («their
  apps … before those apps are eligible»). Con la cuenta ya verificada el resto de trámites se
  reutilizan, pero cada app nueva necesita su closed test de 14 días (varias fuentes de 2026 lo
  confirman; hay debate en la comunidad pero la posición conservadora es: por app).
- **¿El organizador (yo) cuenta?** No: los dueños de la cuenta y testers internos NO cuentan
  para los 12; los 12 deben ser external testers de closed con ópt-in.
- **¿Puedo seguir usando el BL8800 durante los 14 días?** Sí, pero instalado vía Play con su
  cuenta (no cuenta como tester, es tu banco de pruebas).
- **¿Y si no llego a 12 personas reales?** Amigos+familia+compañeros de trabajo del coche.
  Existen «test-for-test» (grupos de Discord/Facebook, appcircle.co.uk) — riesgo bajo-moderado:
  cuentas raras detectables; mejor red propia.
- **¿La cuenta es por persona o por empresa?** Por Google account. La personal muestra nombre
  legal+domicilio en el perfil de desarrollador (transparencia DSA). Si eso incomoda, alias
  público + domicilio de perfil de pagos (no se publica el físico real si usas apartado…
  verifícalo al pagar con tu perfil de Google Payments; el nombre legal SÍ se muestra siempre
  en cuentas personales).
- **Precios de la ficha**: app gratuita; NUNCA hace falta Play Billing para apps gratis.

## 12. Fuentes consultadas (25/11/2026)

**Google (oficial):**
- Getting started / fees: support.google.com/googleplay/android-developer/answer/6112435
- Testing en cuentas personales nuevas (12 testers/14 días, formulario de producción): answer/14151465
- Target API (≥36 desde 31/08/2026): answer/11926878 + developer.android.com/google/play/requirements/target-sdk
- Identidad/verificaciones (DNI, dispositivo, email/teléfono): answer/10841920, answer/14316361, answer/10840893
- Trader status (deadline 01/02/2027; nuevas cuentas, inmediato): answer/17594752
- Data safety («collected» = fuera del dispositivo; on-device no se declara): answer/10787469
- Ubicación en segundo plano (declaración+vídeo+divulgación+política): answer/9799150
- FGS policy (connectedDevice, formulario goo.gle/play-permission-decl-form): answer/16559646
- Minimum scope / LocationButton / FINE_LOCATION declaration (oblig. 27/01/2027): answer/17033915

**Comunidad/complementarias:**
- r/androiddev «Tips for publishing your first app» (2026-05): el asterisco de tablet NO es
  obligatorio; «Publish the changes» tras añadir grupos de testers; empezar la closed test ya.
- appcircle.co.uk / dev.to (2026-10) «7 razones de rechazo de producción»: 14 días CONTINUOS
  (si baja a 11, se reinicia), testers reales usándola, builds nuevos durante el test, respuestas
  concretas al formulario, no aplicar el día 14 exacto.
- ontesters/primetestlab/asogauge 2026: $25 único, sin renovaciones.
- issuetracker 546200928 (surfaceflinger 37.x roto en SwiftShader) → por eso el target 37 se
  compiló y el edge-to-edge se verificó en API 35 (ver HANDOFF.md), no en emulador 37.
