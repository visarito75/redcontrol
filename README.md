# RedControl

App Android (Kotlin + Jetpack Compose) para administrar el acceso a una red
WISP controlando un **router MikroTik (RouterOS)**: amarre IP + MAC, bloqueo de
dispositivos no registrados (zero-trust) y **corte automático por vencimiento
de tiempo**, ejecutado por el propio router aunque el celular esté apagado.

> Primer paso: base compilable y funcional. Modelo A (amarre estático IP+MAC).
> El QR/hotspot (Modelo B) se puede añadir encima de esta misma arquitectura.

---

## 1. Cómo compilar el APK

1. Instala **Android Studio** (versión reciente, con JDK 17).
2. Abre esta carpeta (`File → Open`). Android Studio descargará Gradle 8.9 y las
   dependencias (incluida `me.legrange:mikrotik`). Si falta el wrapper, ejecuta
   una vez en la terminal del proyecto: `gradle wrapper --gradle-version 8.9`.
3. Espera el *Gradle Sync*. Si marca alguna versión de librería, acepta la
   actualización que sugiere Android Studio.
4. Conecta tu celular (o un emulador) y pulsa **Run**, o genera el APK con
   `Build → Build Bundle(s) / APK(s) → Build APK(s)`.
   El APK queda en `app/build/outputs/apk/`.

Requisitos mínimos: Android 8.0 (API 26) o superior.

## 2. Cómo se conecta al MikroTik

La app usa la **API de RouterOS** (puerto 8728, o 8729 con TLS) mediante la
librería `mikrotik-java`. En el router, una sola vez:

```
/ip service enable api
# (recomendado para producción: usar api-ssl en el puerto 8729 con certificado)
```

Crea un usuario dedicado para la app (mejor que usar admin):

```
/user add name=redcontrol password=TU_CLAVE group=full
```

En la pantalla **Vincular con el MikroTik** de la app ingresas IP, puerto,
usuario, contraseña, la interfaz LAN (normalmente `bridge`) y la WAN
(`ether1`). Las credenciales se guardan **cifradas** con el Android Keystore.

## 3. Cómo funciona el corte exacto (lo importante)

- Al vincular, la app crea en el router tres reglas de firewall en la cadena
  `forward`: aceptar conexiones establecidas, aceptar a quien esté en la lista
  `rc_activos`, y **descartar todo lo demás que venga de la LAN** (zero-trust).
- Al registrar un dispositivo: se crea su **lease DHCP estático** y una entrada
  **ARP estática** (amarre real IP+MAC) y se agrega su IP a `rc_activos`.
- Si el plan tiene tiempo, la IP entra en `rc_activos` con un **`timeout`**. El
  reloj del router (NTP) borra esa entrada al cumplirse el plazo y, como el
  firewall solo deja salir a esa lista, **el internet se corta solo, al segundo,
  sin depender del celular**.
- La app (servicio en segundo plano + WorkManager) solo lleva la cuenta
  regresiva, avisa "por vencer" y **re-empuja** lo vigente si el router se
  reinició. No es ella quien corta.

> **Verifica el orden de las reglas** de firewall la primera vez: las dos de
> `accept` deben quedar antes de la de `drop`. Si tu MikroTik ya tenía reglas en
> `forward`, acomódalas en Winbox/WebFig.

## 4. Amarre fuerte (opcional, zero-trust estricto)

Para impedir que un intruso use una IP estática manual, pon la interfaz LAN en
`arp=reply-only` (así solo funcionan los ARP estáticos que crea la app):

```
/interface bridge set [find name=bridge] arp=reply-only
```

Hazlo **después** de registrar tus equipos, o te quedarás sin acceso tú mismo.

## 5. Notas y pendientes (siguientes pasos)

- **RouterOS v6 vs v7**: el interruptor en la pantalla de vinculación ajusta el
  comportamiento. El corte por `timeout` funciona en ambas.
- El "tiempo exacto por fecha/hora de calendario" hoy se ingresa como duración
  (días/horas/minutos). Un selector de calendario es una mejora sencilla.
- La app pide permiso de **notificaciones** (Android 13+) para mostrar la cuenta
  regresiva; concédelo.
- La capa `RouterClient` abstrae el router: para soportar OpenWrt o Linux en el
  futuro solo se agrega otra implementación, sin tocar la UI.
- El punto a vigilar al compilar es la firma de conexión de `mikrotik-java` en
  `MikrotikClient.kt`; si cambiara en otra versión de la librería, es el único
  lugar a ajustar.

## 6. Estructura

```
data/local      Room (dispositivos, subred)
data/secure     credenciales cifradas (Keystore)
data/repo       repositorio (une base local + router)
router          RouterClient (interfaz) + mikrotik/ (implementación RouterOS)
domain          planes de tiempo
work            servicio de cuenta regresiva + worker de reconciliación
ui              Compose: vinculación, mapa de IPs, formulario, escáner
```
