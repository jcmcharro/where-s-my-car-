# Play Store — paquete de publicación ("Where's my car!")

Generado 2026-11-24 para la **v0.4.0 (versionCode 10, targetSdk 37)**. Pegar en el Play Console.
El AAB a subir: `app/build/outputs/bundle/release/app-release.aab` (firmado con la upload key de
`keys/upload-keystore.jks`; activar Play App Signing al crear la app).

## 1. Ficha del listado

### Título (≤30 caracteres)

- ES: `Where's my car!` (15) — nombre propio, sin traducir (`app_name` es `translatable=false`)
- EN/otros: igual.

### Descripción corta (≤80)

- ES: `¿Dónde aparcaste? Tu coche se aparca solo: guarda su sitio al desconectarte.` (75)
- EN: `Where did you park? Your car saves its spot when its radio disconnects from you.` (78)

### Descripción larga (≤4000) — ES

```
¿Sales del coche, te pierdes por el centro o de noche y ya no recuerdas dónde aparcaste?
«Where's my car!» lo recuerda por ti, sin que toques nada:

• Vincula la radio (o los auriculares) del coche a la app. Cuando esa radio se desconecta de tu
  teléfono —es decir, cuando te alejas del coche—, la app guarda la posición exacta en ese mismo
  instante. Sin abrir la app, sin pulsar botones, sin anotar direcciones.
• Al llegar a casa, abre la lista: verás todos los sitios donde "te bajaste", con hora y mapa.
• Toque en la ubicación → Google Maps con el marcador en tu plaza de aparcamiento.
• Una foto del coche (o del entorno) por cada radio: hazla o impórtala desde la galería y ten a
  mano el sitio, el pabellón o la plaza exacta del parking.
• Funciona con la pantalla apagada y con la app cerrada: un servicio en primer plano vigila la
  conexión Bluetooth de tus radios marcadas y graba cada desconexión.
• Notificación al guardar cada ubicación: un toque y se abre Maps.
• Interfaz sencilla y sin anuncios: la app no tiene publicidad ni compras.
• Idiomas: español, inglés, francés, alemán, portugués, chino, árabe y ruso (elige el tuyo en
  «Opciones → Idioma»).

Por qué pide cada permiso:
• Bluetooth (y "Dispositivos cercanos"): para enterarse en el momento exacto en que la radio del
  coche se desconecta de ti, que es justo el instante en que te alejaste del coche y el momento
  que hay que guardar.
• Ubicación (en primer plano y "todo el tiempo"): la desconexión ocurre cuando YA estás lejos del
  coche y con la pantalla apagada; sin acceso en segundo plano el sistema no permite obtener la
  posición en ese momento. La app solo usa la ubicación para guardar el punto de aparcamiento en
  tu teléfono; nunca se envía a ningún servidor.
• "Mostrar notificaciones": para avisarte de cada ubicación guardada y para la notificación
  permanente del servicio que vigila la conexión (exigida por Android para funcionar en
  segundo plano).

Todo ocurre en tu teléfono: la lista, los mapas y las fotos se guardan localmente. La app no tiene
servidores propios: no envía, no sube ni comparte ningún dato.
```

### Descripción larga (≤4000) — EN

```
Do you leave the car, get lost downtown or at night, and can't remember where you parked?
"Where's my car!" remembers for you — you never touch a thing:

• Link your car radio (or headphones) to the app. When that radio disconnects from your phone —
  i.e. when you walk away from the car — the app saves the exact position at that very moment.
  No opening the app, no buttons, no writing addresses down.
• Back home, open the list: every place you "got out of the car", with time and map.
• Tap the location → Google Maps with a pin on your parking spot.
• One photo per radio (the car or its surroundings): take it or import it from your gallery and
  keep the hall/level/plaza at hand.
• Works with the screen off and the app closed: a foreground service watches the Bluetooth
  connection of your marked radios and records every disconnection.
• A notification for each saved location: one tap opens Maps.
• Simple interface, no ads and no in-app purchases.
• Languages: Spanish, English, French, German, Portuguese, Chinese, Arabic and Russian (choose
  yours in "Options → Language").

Why each permission is needed:
• Bluetooth ("Nearby devices"): to know the exact moment the car radio disconnects from you —
  the very moment you walked away, the moment that must be recorded.
• Location (while in use and "all the time"): the disconnection happens when you are ALREADY
  away from the car, often with the screen off; without background location the system won't let
  the app get the position at that moment. Location is used only to store the parking spot on
  your phone; it is never sent to any server.
• "Show notifications": to tell you each location was saved, and for the ongoing notification of
  the service that watches the connection (required by Android for background operation).

Everything stays on your phone: the list, maps and photos are stored locally. The app has no
servers: it never sends, uploads or shares any data.
```

## 2. Material gráfico

| Asset | Fichero | Estado |
|---|---|---|
| Icono de la tienda 512×512 PNG (RGB) | `art/play/storeicon_512.png` | ✅ |
| Gráfico de cabecera (feature graphic) 1024×500 | `art/play/feature_graphic_1024x500.png` | ✅ |
| Capturas de teléfono (mín. 2, máx. 8) | **`art/play/screenshot_main.png`, `art/play/screenshot_check.png`, `art/play/screenshot_help.png`** (BL8800 Pro 1080×2408, v0.4.0, 2026-11-25) | ✅ usar estas; las viejas `art/live_*.png` (0.3.6) quedan solo como referencia |
| Imagen promocional / screenshot de tablet | opcionales | — (teléfono 1080×2408 no sirve para tablet; opcional) |

## 3. Privacidad y cumplimiento

- **Categoría**: Maps/Mapping + Travel & Local (elegir «Mapas y navegación» o «Estilo de vida»;
  la app no usa mapas propios: delega en Google Maps).
- **Público objetivo**: 18+ recomendado (no es un juego, no hay contenido infantil; seleccionar
  «No» en «¿Está diseñada para niños?» y excluir menores al dirigir).
- **Contenido**: sin violencia/sexo/apuestas — cuestionario «no» a todo.
- **Anuncios/compras**: ninguno.
- **Accesibilidad**: sin declaración obligatoria hoy; la UI es grande y con contentDescription
  (pendiente si se pide).
- **Declaración de permisos de ubicación**: el Console pedirá justificar
  `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION`/`ACCESS_BACKGROUND_LOCATION` y
  `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_CONNECTED_DEVICE` (textos abajo, sección 5).

## 4. Política de privacidad (URL pública obligatoria)

Borrador — el usuario debe alojarlo (GitHub Pages, la web personal…; una página estática vale) y
pegar la URL en el Console:

```
Política de privacidad — "Where's my car!" (com.juanca.wheremycar)

Última actualización: 2026-11-24

1. Qué datos recopilamos: ninguno. "Where's my car!" es una aplicación 100% local: la lista de
   radios de Bluetooth, las posiciones de aparcamiento y las fotos se almacenan exclusivamente
   en la memoria de tu teléfono (base de datos local y ficheros de la app).
2. No hay servidores: la aplicación no se conecta a Internet, no tiene analítica, no contiene
   publicidad ni SDKs de terceros que recopilen datos. La ubicación obtenida (incluida la
   obtenida en segundo plano al desconectarse la radio del coche) se utiliza únicamente para
   guardar el punto de aparcamiento en tu dispositivo y no se transmite ni comparte con nadie.
3. El acceso a Google Maps al tocar una ubicación se realiza abriendo la aplicación de Maps de
   tu teléfono (intent estándar); se rigen por la política de privacidad de Google.
4. Permisos y su finalidad: Bluetooth/«dispositivos cercanos» (detectar la desconexión de la
   radio del coche), ubicación en primer plano y en segundo plano (registrar la posición en el
   momento de la desconexión, cuando ya estás lejos del coche), notificaciones (avisos de
   ubicación guardada y notificación del servicio en primer plano exigida por Android).
5. Eliminación: basta con desinstalar la aplicación; todos los datos localizados (lista,
   posiciones, fotos) se borran con ella. También puedes borrar cada posición y cada foto desde
   la propia app.
6. Contacto: <EMAIL — añadir antes de publicar>.
```

## 5. Formularios de "Data safety" y justificación de permisos

### Data safety (cuestionario) — ⚠️ corregido 2026-11-25

- «¿Se recopilan datos?» → **No**. Definición oficial (Help 10787469): «*Collect* means
  transmitting data from your app off a user's device» y «*On-device access/processing* … does
  NOT need to be disclosed as collected». La app no tiene red ni SDKs: ubicación, fotos y lista
  se procesan **solo en el dispositivo** → no se declara nada. (Esto corrige el borrador
  anterior, que decía «Sí, pero no se comparten» — era incorrecto con la definición oficial.)
- El formulario se rellena igualmente (obligatorio en closed/producción; internal testing
  exenta) y sigue pidiendo la **URL de la política de privacidad** (§4).
- Consecuencia en la ficha: «No se comparten datos con terceros» — argumento de venta.
- La URL de la política también debe estar **dentro de la app** (requisito de la política de
  ubicación en segundo plano, Help 9799150) → pendiente en código, ver `PLAY_GUIDE.md` §10.

### Justificación de permisos (campo de texto del Console, ≤1000 caracteres)

`ACCESS_BACKGROUND_LOCATION` + `FOREGROUND_SERVICE_CONNECTED_DEVICE` (pegar ambos si los pide
por separado; traducir al inglés si el Console lo pide — abajo):

ES:
```
La app localiza la radio Bluetooth del coche (A2DP/HFP y broadcasts ACL) y, en el instante exacto
en que el usuario se aleja del coche y la radio se desconecta de su teléfono, debe registrar la
posición para indicarle después dónde aparcó. En ese momento el usuario ya está lejos del coche,
a pie y con la pantalla apagada o la app cerrada: es, por definición, acceso a la ubicación en
segundo plano. Un servicio en primer plano (tipo connectedDevice, con su notificación visible
permanente) mantiene la vigilancia de la conexión y lanza la grabación; es la única forma en
Android de no perder desconexiones con la app cerrada. La ubicación se usa SOLO para guardar el
punto de aparcamiento en el dispositivo; no se comparte, no se sube a ningún servidor ni se usa
para publicidad ni trazado de rutas. El usuario puede revocar el permiso en «Comprobar», y sin él
la app sigue funcionando (guarda el evento sin coordenadas y lo avisa).
```

EN:
```
The app watches the car's Bluetooth radio (A2DP/HFP and ACL broadcasts) and, at the exact instant
the user walks away from the car and the radio disconnects from the phone, it must record the
position to later show where they parked. At that moment the user is already away from the car,
on foot, with the screen off or the app closed: that is, by definition, background location
access. A foreground service (connectedDevice type, with a permanent visible notification) keeps
the connection watched and triggers the recording; it is the only way on Android not to miss
disconnections when the app is closed. Location is used ONLY to store the parking spot on the
device: it is never shared, uploaded to any server, or used for advertising or tracking. Users
can revoke the permission ("Check" screen); without it the app still works (the event is stored
without coordinates and the user is told).
```

## 6. Flujo real del Console (2026: cuenta personal nueva ≠ subir y ya)

**Guía completa, paso a paso, con los gates de 2026 (12 testers × 14 días, declaraciones de
permisos con vídeo, Data safety corregido en §5, trader, fechas límite): ver `PLAY_GUIDE.md`.**

Resumen: crear cuenta personal (US$25 únicos + DNI + verificación de dispositivo con el BL8800
+ trader=non-trader) → crear app → internal testing con este AAB → formularios de permisos
(ubicación en segundo plano + FGS + minimum scope, con vídeo ≤30 s) → **closed testing con
≥12 testers ópt-in durante ≥14 días** (sin eso, Producción está deshabilitada) → «Apply for
production» (cuestionario, revisión ≤7 días) → release en Producción. Timeline: 3-5 semanas.

⚠️ Antes de subir nada: alojar la política (§4) y meter su URL **dentro de la app** (build 11) —
sin ese enlace in-app la declaración de ubicación en segundo plano es rechazable. Ver
`PLAY_GUIDE.md` §10.

Pasos concretos ya cubiertos por nosotros:
1. **Firma de la app**: aceptar Play App Signing (Google custodia la clave de firma); subir como
   **clave de subida** la de `keys/upload-keystore.jks` (el AAB ya va firmado con ella; alias
   `upload`, SHA-256 `93:DB:...:8E:97` — contrastar en el Console).
   ⚠️ NO perder `keys/upload-keystore.jks` + `keystore.properties` (backup externo cifrado): sin
   ellas no se podrá volver a subir (plan B: cuenta de desarrollador + reset de upload key).
2. Subir a **pista interna** `app/build/outputs/bundle/release/app-release.aab` (v0.4.0 /
   versionCode 10; `bundletool validate` sin errores, 2026-11-25) — pero SOLO tras el fix del
   enlace in-app a la política (build 11; ver `PLAY_GUIDE.md` §10 y arriba). La revisión de
   Play es dura con ubicación en segundo plano: el texto de §5 responde exactamente a lo que
   preguntan.
3. Antes de publicar: ✅ hecho — la 0.4.0 está verificada en el BL8800 Pro (2026-11-25,
   `HANDOFF.md`) y las capturas nuevas de la 0.4.0 están en `art/play/screenshot_*.png` (§2).
