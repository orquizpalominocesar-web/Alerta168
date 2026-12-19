# 🚒 Alerta 168

App Android que avisa **con una notificación (con sonido de alarma)** cuando una unidad de la **Compañía 168**
es despachada a una emergencia.

## Cómo funciona

- Cada **30 segundos** lee la página oficial **Emergencias 24 Horas** del CGBVP
  (`https://sgonorte.bomberosperu.gob.pe/24horas`).
- Revisa la columna **Máquinas** de cada parte y busca las unidades de la compañía
  configurada (por defecto 168): `M168-1`, `AMB-168`, `AMB168-2`, `MED-168`, `CIST168-3`…
  (no confunde con 1168, 16, etc.).
- Si aparece una nueva y la emergencia **no está CERRADA**:
  - suena la **alarma** (por el canal de alarma, suena aunque el celular esté en silencio),
  - vibra fuerte,
  - muestra tipo, **dirección, distrito**, unidades, hora y nro. de parte.
  - Al tocar la notificación se abre **Google Maps** en el lugar (si el parte trae coordenadas).
- Si a la misma emergencia luego le mandan **otra unidad de la 168**, vuelve a avisar.
- Funciona sin servidor ni cuentas: solo necesita datos móviles o Wi‑Fi.
- Se vuelve a encender sola si el celular se reinicia.
- El número de compañía se puede cambiar desde la app.

## Compilar el APK (sin instalar Android Studio)

1. Crea un repositorio nuevo en GitHub, por ejemplo `Alerta168`.
2. Sube **todo el contenido** de esta carpeta (incluida la carpeta oculta `.github`).
   - Más fácil: en la página del repo → *Add file → Upload files* → arrastra los archivos
     y carpetas. Si la carpeta `.github` no se sube al arrastrar, créala a mano:
     *Add file → Create new file* y escribe `.github/workflows/compilar-apk.yml`,
     pega el contenido del archivo.
3. Ve a la pestaña **Actions**: se compila solo (2–4 minutos).
4. Cuando termine, en **Releases** aparece `Alerta168.apk`.
   El enlace para el celular de tu papá es:
   `https://github.com/TU_USUARIO/Alerta168/releases/latest`

> También se puede abrir esta carpeta con Android Studio y darle ▶ Run.

## Instalar en el celular (Redmi / Xiaomi)

1. Abrir el enlace de Releases en el celular y descargar `Alerta168.apk`.
2. Permitir "Instalar apps desconocidas" para el navegador cuando lo pida.
3. Abrir **Alerta 168** → permitir **notificaciones**.
4. Tocar **ACTIVAR VIGILANCIA** → aceptar **quitar el ahorro de batería**.
5. Tocar **"2) Abrir configuración de la app"** y en MIUI / HyperOS:
   - **Inicio automático**: activado.
   - **Ahorro de batería**: *Sin restricciones*.
   - (Opcional) En recientes, mantener presionada la app → 🔒 **candado** para que no se cierre.
6. Tocar **🔔 Probar alarma** para escuchar cómo suena.
7. Opcional: en *Notificaciones → Alerta 168 → Emergencias de la compañía* permitir
   que suene con **No molestar**.

## Actualizar

Cada cambio que subas a GitHub genera un APK nuevo en Releases.
Como la firma es siempre la misma (`app/alerta168.keystore`), se instala **encima**
sin borrar nada.

## Limitaciones honestas

- Depende de la página pública del CGBVP: si la página se cae o cambia de formato,
  la app mostrará "Sin conexión con bomberos" en la notificación fija hasta que vuelva.
- Avisa con un retraso de hasta ~30 segundos desde que el parte aparece en la página.
- Mantener el celular despierto para revisar cada 30 s gasta algo más de batería.
- Es un apoyo, **no reemplaza** la central ni la radio de la compañía.
