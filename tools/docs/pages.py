"""The pages of the documentation, for one language.

t: the texts of lang/<code>.json. a: what the app calls something, given its Spanish name.
Labels and descriptions of the app are never written here: they are taken from its translations.
"""
import html
import re

REPO = "https://github.com/kevxngg/monitor-root"
APK = REPO + "/releases/latest/download/MonitorRoot.apk"
SHIZUKU = "https://shizuku.rikka.app/"


def after_colon(s):
    """The home page says "New: ..."; the guide keeps the sentence alone."""
    s = re.sub(r"^[^:：]*[:：]\s*", "", s)
    return s[:1].upper() + s[1:]


def rich(s):
    s = html.escape(s, quote=False)
    s = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", s)
    return re.sub(r"\[(.+?)\]\((.+?)\)", r'<a href="\2">\1</a>', s)


def access_rows(t, mark="✓"):
    rows = [("acc1", 1, 1, 1), ("acc2", 1, 1, 0), ("acc3", 1, 1, 0), ("acc4", 1, 0, 0)]
    return [[t[k]] + [mark if x else "" for x in on] for k, *on in rows]


def compare_rows(t):
    no, yes = "–", "✓"
    return [(t["cmp1"], yes, no), (t["cmp2"], yes, t["cmp2a"]), (t["cmp3"], yes, no), (t["cmp4"], yes, no),
            (t["cmp5"], yes, t["cmp5a"]), (t["cmp6"], yes, yes), (t["cmp7"], yes, no)]


def pages(code, t, a, up):
    """[(group, [(slug, icon, title, summary, body)])]. up: path from a page to the root of the site."""
    link = lambda slug, text: f'<a href="../{slug}/">{rich(text)}</a>'
    p = lambda *s: "".join(f"<p>{rich(x)}</p>" for x in s)
    h = lambda i, s: f'<h2 id="{i}">{rich(s)}</h2>'
    note = lambda s: f'<p class="note">{rich(s)}</p>'
    warn = lambda s: f'<p class="note note--warn">{rich(s)}</p>'
    clean = lambda s: re.sub(r"^(\\n|\s)+", "", s)
    ol = lambda *s: "<ol>" + "".join(f"<li>{x}</li>" for x in s) + "</ol>"
    bul = lambda *s: "<ul>" + "".join(f"<li>{rich(x)}</li>" for x in s) + "</ul>"
    shot = lambda k, alt: (f'<img class="shot" src="{up}img/l10n/{code}/{k}.jpg" width="720" height="1493" loading="lazy" '
                           f'alt="{html.escape(alt)}">')
    names = lambda *s: '<p class="names">' + "".join(f"<span>{rich(a(x) if x else '')}</span>" for x in s) + "</p>"

    def table(rows, head=None, cls=""):
        th = "<thead><tr>" + "".join(f'<th scope="col">{rich(c)}</th>' for c in head) + "</tr></thead>" if head else ""
        body = "".join("<tr>" + f'<th scope="row">{rich(r[0])}</th>' + "".join(f"<td>{rich(c)}</td>" for c in r[1:]) + "</tr>" for r in rows)
        return f'<div class="tbl {cls}"><table>{th}<tbody>{body}</tbody></table></div>'

    opts = lambda *rows: table(rows, (t["d_opt"], t["d_what"]))
    code_ = lambda s: (f'<div class="code" dir="ltr"><pre><code>{html.escape(s)}</code></pre>'
                       f'<button type="button" data-copy data-done="{html.escape(a("Copiado"))}">{a("Copiar")}</button></div>')
    issue = f'<a href="{REPO}/issues/new">{t["a6l"]}</a>'
    get = f'<p><a class="play" href="{APK}">{t["cta_download"]}</a></p>'
    steps = ol(*(f"<strong>{rich(t[f'i{i}'])}.</strong> {rich(t[f'i{i}p'])}" for i in range(1, 5)))
    basic = a("Básico")
    basic_procs = a("Modo básico: Android solo deja ver los procesos de Monitor. Conecta con root o con Shizuku para verlos todos.")
    basic_page = a("Modo básico: esta página necesita root o Shizuku para funcionar completa.")
    feats = [("processes", "f1", "f1p"), ("performance", "f2", "f2p"), ("history", "f_hist", "f_hist_p"), ("network", "f_net", "f_net_p"),
             ("floating", "f3", "f3p"), ("games", "f4", "f4p"), ("app-history", "f6", "f6p"), ("startup", "f7", "f7p"),
             ("details", "f8", "f8p"), ("services", "f9", "f9p"), ("users", "f10", "f10p"), ("alerts", "f11", "f11p"),
             ("settings", "f_look", "f_look_p")]
    feat_table = '<div class="tbl"><table><tbody>' + "".join(
        f'<tr><th scope="row">{link(s, t[n])}</th><td>{rich(t[d])}</td></tr>' for s, n, d in feats) + "</tbody></table></div>"

    start = [
        ("quick", "bolt", t["d_quick"], t["d_quick_p"],
         h("install", t["i_h"]) + get + steps + note(t["d_tip"]) +
         h("look", t["d_look1"]) + ol(rich(t["d_look2"]), rich(t["d_look3"]), rich(t["d_look4"])) +
         h("yours", t["h_mod"]) + p(t["g_look"], t["g_float"])),
        ("about", "info", t["d_about"], t["d_about_p"],
         h("features", t["nav_features"]) + feat_table +
         h("compare", t["cmp_h"]) + table(compare_rows(t), (t["cmp_need"], "Monitor", t["cmp_and"]), "tbl--marks") + p(t["cmp_note"])),
        ("install", "down", t["d_inst"], t["i_intro"],
         h("requirements", t["r_h"]) + table([(t[k], t[k + "_v"]) for k in ("r_os", "r_access", "r_chip", "r_size", "r_lang", "r_price")]) +
         h("steps", t["nav_install"]) + get + steps +
         h("updates", a("Actualizaciones")) + p(t["f12p"], t["d_upd_p"]) +
         h("checksum", t["d_sum"]) + p(t["d_sum_p"]) + f'<p class="sum" data-sum data-fail="{html.escape(t["d_fail"])}"><code dir="ltr">…</code></p>' +
         code_("sha256sum Monitor-Root-*.apk") +
         h("uninstall", t["d_un"]) + p(t["d_un_p"])),
        ("access", "key", t["chip_access"], t["g_access"],
         h("table", t["r_access"]) + table(access_rows(t), ("", "Root", "Shizuku", basic), "tbl--marks") +
         h("root", "Root") + p(a("Magisk, KernelSU o APatch. Todas las funciones, incluidos el modo de energía y los ajustes de CPU y GPU.")) + note(t["a2"]) +
         h("shizuku", "Shizuku") + p(a("Sin root. Monitor lee todo el sistema y puede finalizar apps; las funciones que cambian el sistema necesitan root."), t["d_shz"]) +
         f'<p><a href="{SHIZUKU}">shizuku.rikka.app</a></p>' +
         h("basic", basic) + p(a("Batería, memoria, red, almacenamiento y estado térmico. Android no deja ver los procesos de otras apps ni los sensores."))),
    ]
    use = [
        ("interface", "grid", t["d_ui"], t["d_ui_p"],
         h("search", t["d_find"]) + p(a("Busca un nombre, paquete o PID…")) +
         h("columns", a("Columnas")) + p(a("Elige qué columnas ver. Para cambiar el ancho de una columna, arrastra el borde derecho de su título."),
                                          a("Para elegir las columnas de una pestaña, mantén pulsado el título de una columna o usa Más → Columnas…")) +
         h("run", a("Ejecutar nueva tarea")) + p(a("Escribe el nombre de una app para abrirla, o un comando para ejecutarlo.")) +
         bul(a("Crear esta tarea con privilegios de administrador (root)")) +
         h("speed", a("Velocidad de actualización en tiempo real")) + p(a("Cada cuánto se actualizan los datos")) +
         names("Alta (0,5 s)", "Normal (1 s)", "Baja (4 s)", "En pausa") +
         h("designs", t["f_look"]) + p(t["f_look_p"])),
        ("processes", "grid", t["f1"], t["f1p"],
         shot("processes", t["f1"]) + p(t["g_proc2"], t["g_proc3"]) +
         h("actions", t["d_acts"]) + p(t["g_proc1"]) +
         opts((a("Finalizar tarea"), t["d_end"]), (a("Modo de eficiencia"), t["d_eff"]), (a("Reglas por app"), t["f_rules_p"]),
              (a("Archivos abiertos"), t["d_files"])) +
         warn(a("Es un proceso del sistema. Si lo finalizas, el teléfono puede volverse inestable o reiniciarse.")) +
         h("rules", a("Reglas por app")) + p(a("Monitor la vuelve a aplicar cada vez que la app se abre, mientras Monitor esté abierto.")) +
         names("Prioridad", "Núcleos que puede usar") +
         h("colors", a("Colores de procesos")) + p(a("Colorea las filas de Procesos y Detalles según el tipo de proceso.")) +
         names("Procesos suspendidos", "Sistema y procesos nativos", "Servicios y apps en segundo plano") +
         h("basic", basic) + p(basic_procs)),
        ("performance", "pulse", t["f2"], t["f2p"],
         shot("memory", t["f2"]) + p(t["g_perf"]) +
         h("continuous", a("Gráficos continuos")) + p(a("Las curvas se deslizan entre lecturas. Apágalo para gastar menos batería.")) +
         h("readings", t["d_reads"]) + p(f'→ [{t["d_met"]}](../metrics/)') +
         "".join(f"<h3>{rich(n)}</h3>" + names(*k) for n, k in (
             ("CPU", ("Uso", "Tiempo del kernel", "Velocidad", "Procesos", "Subprocesos", "Tiempo activo", "Carga media", "Frecuencia por núcleo", "Tipos de núcleo", "Gobernador", "Temperatura")),
             (a("Memoria"), ("Uso de memoria", "Disponible", "Confirmada", "En caché", "Libre", "Activa", "Inactiva", "Swap / ZRAM", "Compresión de ZRAM", "Composición de memoria")),
             (a("Disco"), ("Tiempo activo", "Velocidad de lectura", "Velocidad de escritura", "Tiempo de respuesta medio", "Capacidad", "Sistema de archivos", "Leído desde el encendido", "Escrito desde el encendido")),
             ("Wi‑Fi", ("Recibir", "Enviar", "Intensidad", "Calidad de señal", "Banda", "Canal", "Velocidad del vínculo", "Dirección IPv4", "Dirección IPv6")),
             (a("Datos móviles"), ("Recibir", "Enviar", "Operador", "Tipo de red", "Itinerancia")),
             ("GPU", ("Uso", "Frecuencia", "Temperatura", "Modelo", "Versión del controlador", "Memoria de GPU en uso", "Pantalla")),
             (a("Batería"), ("Carga", "Potencia", "Corriente", "Voltaje", "Temperatura", "Salud de la batería", "Capacidad de diseño", "Ciclos de carga", "Tipo de carga")))) +
         h("basic", basic) + p(a("Modo básico: Android oculta el uso de la CPU, los sensores y la actividad del disco. La memoria, la red y la batería son reales."))),
        ("history", "history", t["f_hist"], t["f_hist_p"],
         shot("history", t["f_hist"]) + p(t["g_hist1"]) +
         h("closed", a("Registrado por Android")) + p(t["g_hist2"], a("Línea discontinua: sin registros, con el teléfono en reposo o apagado.")) +
         h("record", a("Grabar historial")) + p(re.split(r"[.。।]\s*", a("Aún no hay registros. Monitor guarda uno cada 10 segundos mientras está abierto."), maxsplit=1)[1],
                                                a("Se guarda solo en este teléfono, durante 24 horas. Con Monitor cerrado se completa con una lectura breve cada pocos minutos y con lo que registra Android, sin dejar nada en segundo plano. Desliza el dedo por el gráfico para ver cada momento.")) +
         opts((a("Borrar historial"), a("Se eliminarán los registros de las últimas 24 horas.")))),
        ("network", "net", t["f_net"], t["f_net_p"],
         p(t["g_net"]) + h("connections", a("Conexiones")) + p(t["d_loc"]) +
         h("state", t["d_st"]) + table([(a("Establecida"), t["d_st1"]), (a("Escuchando"), t["d_st2"]), (a("Conectando"), t["d_st3"]), (a("Cerrando"), t["d_st4"])],
                                       (a("Estado"), t["d_what"])) +
         h("basic", basic) + p(a("Android no dejó leer las estadísticas de red. Monitor necesita root o Shizuku para darse ese permiso."))),
        ("app-history", "history", t["f6"], t["f6p"],
         names("Tiempo de uso", "Tiempo de CPU", "Wi‑Fi", "Datos móviles") +
         h("period", a("Hoy") + " · " + a("Últimos 30 días")) + names("Últimas 24 horas", "Últimos 7 días", "Últimos 30 días") +
         h("clear", a("Eliminar historial de uso")) + p(a("Monitor empezará a contar el uso desde ahora. Las estadísticas propias de Android no se borran."))),
        ("battery", "bolt", a("Batería"), t["g_batt"],
         shot("battery", a("Batería")) +
         h("screen", a("Pantalla encendida")) + p(after_colon(t["n_bat_p"]), a("Concede el acceso de uso para ver el tiempo de pantalla.")) +
         names("Por aplicación", "Por componente", "En pantalla", "Segundo plano") +
         h("history", a("Historial de batería")) + p(t["f5p"], a("Las estimaciones aparecen tras unos 15 minutos de uso.")) +
         names("Nivel de carga", "Tiempo restante estimado", "Tiempo hasta carga completa", "Velocidad de carga", "Velocidad de descarga", "Temperatura máxima (24 h)") +
         h("access", t["r_access"]) + p(a("No se pudo leer el uso de batería. Hace falta root o Shizuku."))),
        ("startup", "speed", t["f7"], t["f7p"],
         p(t["g_start"]) +
         h("back", a("Mantener deshabilitadas")) + p(a("Algunas apps vuelven a activarse solas. Monitor las desactiva otra vez. Si una sigue volviendo, hibérnala: no se abrirá hasta que la abras tú.")) +
         h("access", t["r_access"]) + p(a("Con Shizuku solo se puede cambiar Monitor. Las demás apps necesitan root."))),
        ("details", "list", t["f8"], t["f8p"],
         h("actions", t["d_opt"]) +
         opts((a("Establecer prioridad"), t["d_prio"]), (a("Establecer afinidad"), a("¿Qué núcleos pueden ejecutar este proceso?")),
              (a("Suspender proceso"), t["d_susp"]),
              (a("Finalizar árbol de procesos"), a("Se finalizará este proceso y todos los que inició. Si son procesos del sistema, el teléfono puede reiniciarse."))) +
         warn(a("Es un proceso del sistema: suspenderlo puede congelar el teléfono hasta que lo reinicies.")) +
         h("props", a("Propiedades")) + names("Proceso padre (PPID)", "En ejecución desde hace", "Ejecutable", "Línea de comandos", "Prioridad OOM", "Memoria en swap", "Núcleos permitidos", "Archivos abiertos")),
        ("services", "puzzle", t["f9"], t["f9p"],
         names("Iniciar", "Detener", "Reiniciar", "Mostrar solo en ejecución") +
         warn(clean(a("\\n\\nEs un servicio del sistema: detenerlo puede dejar el teléfono inestable o hacer que se reinicie."))) +
         h("access", t["r_access"]) + p(a("Esta función cambia el sistema. Conecta con root en Configuración para usarla."))),
        ("users", "people", t["f10"], t["f10p"], p(t["d_usr"])),
    ]
    tools = [
        ("floating", "float", t["f3"], t["f3p"],
         p(t["g_float"]) + h("designs", t["d_designs"]) + names("Panel completo", "Compacto", "Gamer", "Retro", "Barra") +
         h("options", a("Opciones de vista")) +
         opts(*((a(x), a(y)) for x, y in (
             ("Datos del monitor flotante", "Qué muestran los diseños Compacto y Barra. Quita lo que no uses para que ocupe menos."),
             ("Color del monitor flotante", "Un solo color para todo, o los colores originales"),
             ("Fondo del monitor flotante", "El de cada diseño, negro o claro"),
             ("Transparencia", "Qué tan transparente es el panel flotante")))) +
         h("tile", a("Botón de ajustes rápidos")) + p(a("Enciende o apaga el monitor flotante desde el panel de notificaciones."), a("Edita el panel de ajustes rápidos y arrastra el botón Monitor.")) +
         h("widget", a("Widget")) + p(a("CPU, RAM, temperatura y batería en la pantalla de inicio. También puedes añadirlo desde los widgets de tu teléfono."))),
        ("games", "game", t["f4"], t["f4p"],
         shot("games", a("Juegos")) + p(t["g_game"], a("Toca un juego para abrirlo con el modo juego. Mantén pulsado para darle sus propios ajustes o quitarlo.")) +
         h("profiles", a("Perfil de rendimiento")) + p(a("Se aplica al abrir uno de tus juegos y se deshace al cerrarlo.")) +
         opts(*((a(x), a(y)) for x, y in (
             ("Sin cambios", "El teléfono decide"), ("Eficiencia", "Menos calor y batería"), ("Equilibrado", "Como viene de fábrica"), ("Rendimiento", "CPU al máximo"),
             ("Modo Diablo", "Todo el chip al máximo: CPU y GPU fijas arriba y sin límites de calor, de batería ni del fabricante.")))) +
         h("per-game", a("Ajustes del juego")) + p(a("Nuevo: mantén pulsado un juego para darle su propia resolución, formato, frecuencia y rendimiento. Mientras juegas, toca el monitor flotante para cambiarlos.")) +
         opts(*((a(x), a(y)) for x, y in (
             ("Resolución", "Menos resolución da más FPS y menos calor, pero se ve menos nítido."),
             ("Límite de FPS", "Un límite que el teléfono aguante evita tirones y calor."),
             ("Formato de pantalla", "La imagen toma esa forma mientras juegas, con franjas negras alrededor.")))) +
         p(a("La resolución, el formato y el límite de FPS se ven bien al volver a abrir el juego. Algunos juegos con protección contra trampas podrían no permitir cambios: úsalo bajo tu responsabilidad.")) +
         h("during", a("Durante la partida")) +
         opts(*((a(x), a(y)) for x, y in (
             ("Mostrar el monitor flotante", "Se oculta al salir del juego."),
             ("Cerrar apps en segundo plano", "Cierra tus apps y no las deja abrirse hasta que salgas del juego. Sus notificaciones pueden llegar con retraso."),
             ("No molestar", "Silencia las notificaciones mientras juegas."),
             ("Frecuencia de pantalla", "Si el juego no llega a los FPS de la pantalla, una frecuencia más baja los mantiene estables."),
             ("Guardar resumen de partidas", "FPS, temperatura y batería de cada partida.")))) +
         h("diablo", a("Modo Diablo")) + warn(t["g_diablo"]) +
         p(a("El teléfono se calentará mucho más de lo normal. El calor sostenido degrada la batería, puede hacer que se hinche y, en casos extremos, dañar componentes."),
           re.sub("%d", lambda m, n=iter(("46", "95")): next(n), a("Monitor lo desactiva solo si la batería llega a %d °C o la CPU a %d °C, o al salir del juego. La protección crítica del sistema no se toca.")),
           a("Úsalo con un cooler para teléfono y sin funda. Si juegas cargando, usa el cargador original."),
           a("El creador de Monitor no se hace responsable de los daños que pueda sufrir el teléfono.")) +
         opts((a("Overclock de la GPU (experimental)"), "MediaTek. " + a("Sube de 50 en 50 y prueba cada paso: si es demasiado, el juego se cierra o el teléfono se reinicia. Si se reinicia, el overclock se desactiva solo."))) +
         h("access", t["r_access"]) + p(a("Sin root ni Shizuku el modo juego solo guarda el resumen: no cambia el perfil ni las demás opciones."))),
        ("power", "speed", a("Modo de energía"), a("Cambia cómo la CPU equilibra rendimiento y batería."),
         opts(*((a(x), a(y)) for x, y in (
             ("Mejor eficiencia energética", "La CPU trabaja a la mínima frecuencia para ahorrar batería."),
             ("Equilibrado", "La frecuencia sube y baja sola según la carga, como viene de fábrica."),
             ("Mejor rendimiento", "La CPU trabaja siempre a la máxima frecuencia.")))) +
         note(a("El cambio dura hasta que reinicies el teléfono.")) +
         h("cpu", a("Ajustes avanzados de la CPU")) + names("Gobernador", "Frecuencia mínima", "Frecuencia máxima") +
         p(a("La frecuencia sube y baja sola según la carga, dentro de estos límites."), a("Algunos fabricantes restablecen estos valores automáticamente.")) +
         h("gpu", a("Ajustes de la GPU")) + p(a("En este procesador la GPU se fija a una frecuencia. Elige Automática para volver al control normal.")) +
         h("access", t["r_access"]) + p(a("Shizuku: lectura del sistema. El modo de energía y los ajustes de CPU y GPU necesitan root."))),
        ("alerts", "bell", t["f11"], t["g_alert"],
         opts(*((a(x), a(y)) for x, y in (
             ("Temperatura alta", "Avisa si el teléfono supera esta temperatura."),
             ("CPU en segundo plano", "Avisa si una app usa mucha CPU sin estar en pantalla, con un botón para finalizarla."),
             ("Límite de carga", "Avisa cuando la batería llega a este nivel mientras carga.")))) +
         note(a("Las alertas se revisan cada pocos minutos, también con la app cerrada."))),
        ("settings", "gear", a("Configuración"), t["g_look"],
         shot("settings", a("Configuración")) + p(t["n_set_p"]) +
         opts(*((a(x), a(y)) for x, y in (
             ("General", "Idioma, conexión, página de inicio y velocidad"), ("Apariencia", "Estilo, tema, colores y tamaño del texto"),
             ("Monitor flotante", "Panel sobre otras apps, widget y botón rápido"), ("Alertas y batería", "Temperatura, CPU, carga y segundo plano"),
             ("Procesos y reglas", "Vista de la lista, colores, eficiencia y reglas"), ("Actualizaciones y ayuda", "Versiones nuevas, diagnóstico y prueba de FPS"),
             ("Acerca de", "Tu teléfono, licencia y agradecimientos")))) +
         h("look", t["h_mod"]) +
         opts(*((a(x), a(y)) for x, y in (
             ("Estilo de interfaz", "Cambia el diseño de toda la app. Se reinicia para aplicarlo."), ("Tema de la aplicación", "Elige la apariencia de la app"),
             ("Color de acento", "Botones, selección y detalles de toda la app"), ("Tamaño del texto", "Agranda los textos de la app")))) +
         "<h3>" + rich(a("Tema de la aplicación")) + "</h3>" +
         names("Claro", "Oscuro", "Negro puro", "Medianoche", "Nord", "Drácula", "Bosque", "Café", "Gruvbox", "Solarized oscuro", "Alto contraste", "Solarized claro", "Papel", "Lavanda", "Menta") +
         h("general", a("General")) +
         opts(*((a(x), a(y)) for x, y in (
             ("Página de inicio predeterminada", "La página que se abre al iniciar la app"),
             ("Velocidad de actualización en tiempo real", "Cada cuánto se actualizan los datos"),
             ("Gráficos continuos", "Las curvas se deslizan entre lecturas. Apágalo para gastar menos batería."),
             ("Buscar actualizaciones al abrir", "Avisa cuando hay una versión nueva en GitHub")))) +
         h("view", a("Opciones de vista")) +
         opts(*((a(x), a(y)) for x, y in (
             ("Agrupar por tipo", "Separa aplicaciones, procesos en segundo plano y de Android"),
             ("Mostrar nombres de paquete", "Muestra com.ejemplo.app en lugar del nombre de la app"),
             ("Colores de procesos", "Colorea las filas de Procesos y Detalles según el tipo de proceso.")))) +
         h("tools", a("Ayuda")) +
         opts((a("Informe de diagnóstico"), a("Qué funciones van bien y cuáles fallan en este teléfono. Se guarda solo aquí: no se envía nada a menos que lo compartas.")),
              (a("Probar medición de FPS"), a("Comprueba qué métodos de medición funcionan en este teléfono.")))),
    ]
    aid = [
        ("help", "help", t["g_help"], t["g_help1"],
         p(t["g_help2"]) +
         h("messages", t["d_msg"]) + "<h3>" + rich(a("Conexión")) + "</h3>" +
         bul(a("No se obtuvo acceso root. Dale permiso a Monitor en Magisk / KernelSU."), a("No se pudo conectar con Shizuku. Comprueba que esté iniciado."),
             a("Monitor tiene el permiso denegado en Shizuku. Ábrelo y permite Monitor en la lista de apps.")) +
         "<h3>" + rich(a("Actualizaciones")) + "</h3>" +
         bul(a("No se pudo establecer una conexión segura con GitHub. Revisa la fecha y hora del teléfono."),
             a("Hay DNS privado activo y podría estar relacionado. Prueba DNS automático o desactívalo temporalmente y vuelve a buscar."),
             a("No se pudo instalar automáticamente. Puedes descargarla desde el navegador.")) +
         "<h3>" + rich(t["f4"]) + "</h3>" +
         bul(a("Falta el acceso de uso: el modo juego no puede saber qué juego está abierto."), a("Falta el permiso para mostrar el monitor flotante sobre otras apps."),
             a("Las notificaciones de Monitor están desactivadas: no verás el resumen ni los avisos de temperatura.")) +
         "<h3>" + rich(t["d_reads"]) + "</h3>" +
         bul(a("No se pudo leer el uso de la GPU en este chip."), a("El acceso o el kernel no dejan leer el disco de cada proceso.")) +
         h("report", t["q6"]) + f'<p>{rich(t["a6"])} {issue}</p>'),
        ("metrics", "pulse", t["d_met"], t["d_met_p"],
         "".join(h(i, n) + table(r) for i, n, r in (
             ("cpu", "CPU", [(a("Uso"), t["m_use"]), (a("Tiempo del kernel"), t["m_kern"]), (a("Carga media"), t["m_load"])]),
             ("memory", a("Memoria"), [(a("En caché"), t["m_cache"]), ("ZRAM", t["m_zram"]),
                                       (a("Confirmada"), re.split(r"[:：]\s*", a("Confirmada: memoria que las apps reservaron. Android permite reservar más de la que existe, por eso puede superar el límite."), maxsplit=1)[-1])]),
             ("disk", a("Disco"), [(a("Tiempo de respuesta medio"), t["m_resp"])]),
             ("battery", a("Batería y temperatura"), [(a("Potencia"), t["m_pow"]), (a("Cerca del límite térmico"), t["m_therm"])]),
             ("fps", "FPS", [(a("FPS bajo (1 %)"), t["m_low"])])))),
        ("faq", "help", t["q_h"], t["hero_tag"],
         "".join(h(f"q{i}", t[f"q{i}"]) + (p(t[f"a{i}"]) if i < 6 else f'<p>{rich(t["a6"])} {issue}</p>') for i in range(1, 7))),
        ("privacy", "shield", t["d_priv"], t["a5"],
         table([("Root / Shizuku", t["p_root"]), (t["p_net"], t["p_net_p"]), (a("Notificaciones"), t["p_notif"]),
                (t["p_over"], a("Muestra CPU, GPU, RAM, temperatura y FPS encima de otras apps")), (t["p_usage"], t["p_usage_p"])], (t["p_name"], t["d_what"])) +
         h("history", t["f_hist"]) + p(a("Se guarda solo en este teléfono, durante 24 horas. Con Monitor cerrado se completa con una lectura breve cada pocos minutos y con lo que registra Android, sin dejar nada en segundo plano. Desliza el dedo por el gráfico para ver cada momento."))),
        ("build", "code", t["d_build"], t["h_oss_p"],
         p(t["d_build_p"]) + code_("git clone https://github.com/kevxngg/monitor-root.git\ncd monitor-root\ngradle assembleDebug") +
         p(t["d_build_o"]) + code_("app/build/outputs/apk/debug/") + p(t["lic"])),
        ("changelog", "update", t["n_h"], t["d_all"],
         f'<div class="log" data-log data-fail="{html.escape(t["d_fail"])}" lang="en" dir="ltr"><p>…</p></div><p><a href="{REPO}/releases">{t["n_all"]}</a></p>'),
    ]
    return [(t["d_g1"], start), (t["d_g2"], use), (a("Herramientas"), tools), (t["d_g4"], aid)]
