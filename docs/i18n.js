/* Page translations. English is the text already in index.html; every other language
   overrides it key by key and falls back to English for anything missing.
   The language follows the phone or browser (navigator.languages); the picker in the
   top bar overrides it and is remembered. Arabic switches the page to right-to-left. */
(function () {
  var EN_NAMES = { en: "English", es: "Spanish", pt: "Portuguese", fr: "French", de: "German", it: "Italian", ru: "Russian", ar: "Arabic", hi: "Hindi", id: "Indonesian", zh: "Chinese", ja: "Japanese", ko: "Korean" };
  var NAMES = { en: "English", es: "Español", pt: "Português", fr: "Français", de: "Deutsch", it: "Italiano", ru: "Русский", ar: "العربية", hi: "हिन्दी", id: "Bahasa Indonesia", zh: "中文", ja: "日本語", ko: "한국어" };
  var RTL = { ar: true };
  var SHOTS = { es: "img/screens/network-es.jpg" };
  var T = {
es: {
title:"Monitor Root: administrador de tareas para Android con root",nav_label:"Secciones",nav_features:"Funciones",nav_install:"Instalar",nav_notes:"Novedades",nav_faq:"Preguntas",lang_label:"Idioma",
hero_tag:"El administrador de tareas para Android con root.",hero_lead:"Mira todo lo que hace tu teléfono en tiempo real: procesos, CPU, GPU, memoria, red por app, batería y temperaturas, con el aspecto del administrador de tareas de Windows 11.",
cta_download:"Descargar APK",cta_source:"Código en GitHub",chip_free:"Gratis y sin anuncios",chip_access:"Root o Shizuku",chip_android:"Android 8.0+",chip_size:"Unos 2 MB",
win_alt:"Ilustración de la pestaña Rendimiento de Monitor Root con una gráfica de CPU en movimiento",w_perf:"Rendimiento",w_live:"Demo en vivo",w_mem:"Memoria",w_disk:"Disco 0",w_cores:"8 núcleos",w_util:"% de uso",w_60:"60 segundos",w_use:"Uso",w_speed:"Velocidad",w_proc:"Procesos",
f_h:"Todo el administrador de tareas, en tu teléfono",f_intro:"Las secciones que conoces de Windows 11, hechas para Android. Con root ves y controlas todos los procesos del sistema, no solo tus apps.",
new_badge:"Nuevo en 4.4",f_net:"Red por app",f_net_p:"Velocidad de descarga y subida de cada app en tiempo real, los datos que usó hoy por Wi‑Fi y datos móviles, y sus conexiones abiertas: dirección, servicio y estado. En el teléfono es una lista sencilla que ordenas por velocidad, datos de hoy, conexiones o nombre.",f_net_alt:"Pestaña Red de Monitor Root con la velocidad, los datos de hoy y las conexiones de cada app",
f1:"Procesos",f1p:"Apps, procesos en segundo plano y de Android con su uso de CPU, memoria y disco. Finaliza tareas o activa el modo de eficiencia.",
f2:"Rendimiento",f2p:"Gráficas de 60 segundos de CPU (general o por núcleo), memoria, disco, Wi‑Fi, datos móviles, GPU y temperatura.",
f3:"Monitor flotante",f3p:"CPU, GPU, RAM, temperatura y FPS encima de cualquier app, en cinco diseños. Tócalo dos veces para abrir Monitor.",
f4:"Modo juego",f4p:"Tu perfil y el monitor flotante arrancan con tus juegos, y cada sesión se guarda con sus FPS, temperatura y batería.",
f5:"Batería y energía",f5p:"Historial de batería de las últimas 24 horas completas, tiempo restante y modos de energía como en Windows 11.",
f6:"Historial de aplicaciones",f6p:"Tiempo de uso, tiempo de CPU y datos por app en las últimas 24 horas, 7 o 30 días.",
f7:"Aplicaciones de arranque",f7p:"Mira qué apps se inician solas al encender el teléfono y desactívalas.",
f8:"Detalles",f8p:"Todos los procesos por PID: prioridad, afinidad de núcleos, suspender o finalizar el árbol completo.",
f9:"Servicios",f9p:"Servicios de Android y de las apps, para iniciarlos, detenerlos y reiniciarlos.",
f10:"Usuarios",f10p:"Consumo por usuario y perfil de trabajo.",
f11:"Alertas",f11p:"Temperatura alta, apps que gastan CPU en segundo plano y límite de carga.",
f12:"Actualizaciones en la app",f12p:"Las versiones nuevas llegan con un aviso y se instalan con un toque.",
i_h:"Instálalo en cuatro pasos",i_intro:"Funciona con root (Magisk, KernelSU, APatch o temporal) o, sin root, con Shizuku.",
i1:"Descarga el APK",i1p:"Desde el botón de arriba o la página de Releases en GitHub.",i2:"Permite apps desconocidas",i2p:"Android lo pide una vez, para tu navegador o gestor de archivos.",i3:"Conecta Monitor",i3p:"Elige «Conectar con root» y acepta tu gestor de root, o «Conectar con Shizuku» con Shizuku en marcha.",i4:"Listo",i4p:"Las próximas versiones llegan dentro de la app.",
r_h:"Requisitos del sistema",r_os:"Android",r_os_v:"8.0 o superior",r_access:"Acceso",r_access_v:"Root para todas las funciones, o Shizuku sin root",r_chip:"Procesadores",r_chip_v:"Snapdragon, MediaTek, Exynos y otros",r_size:"Tamaño",r_size_v:"Unos 2 MB",r_lang:"Idiomas de la app",r_lang_v:"17, entre ellos español, inglés, ruso, árabe, chino, japonés y coreano",r_price:"Precio",r_price_v:"Gratis, sin anuncios, código abierto (AGPL-3.0)",
n_h:"Notas del parche",n_all:"Todas las versiones en GitHub",n_en:"Las notas están escritas en inglés.",
q_h:"Preguntas",q1:"¿Funciona sin root?",a1:"Sí, con Shizuku. Monitor lee procesos, CPU, memoria, red, almacenamiento, batería, temperaturas y FPS, y puede cerrar apps. Lo que cambia el sistema, y algunas lecturas que Android bloquea, siguen necesitando root; la app las marca como «Solo con root».",
q2:"¿Funciona con root temporal?",a2:"Sí. Funciona igual mientras el root temporal está activo. Ese root se pierde al reiniciar, así que actívalo de nuevo después de cada reinicio.",
q3:"¿Es gratis?",a3:"Sí. Gratis, sin anuncios, y el código está en GitHub.",
q4:"¿Puede dañar mi teléfono?",a4:"Mirar es seguro. Finalizar procesos o servicios del sistema puede reiniciar el teléfono, por eso la app pregunta antes.",
q5:"¿Envía mis datos a algún sitio?",a5:"No. Todo se queda en tu teléfono. La única conexión es a GitHub, para buscar una versión nueva.",
q6:"¿Cómo reporto un problema?",a6:"Abre un reporte en GitHub. En la app, Ajustes → Acerca de copia la información de tu dispositivo para el reporte.",a6l:"Abrir un reporte",
foot:"Monitor Root es un proyecto de kevxngg. Sin relación con Microsoft ni Apple.",dock_get:"Bajar",v_latest:"Última versión",v_ver:"Versión {v}"},
pt: {
title:"Monitor Root: gerenciador de tarefas para Android com root",nav_label:"Seções",nav_features:"Recursos",nav_install:"Instalar",nav_notes:"Novidades",nav_faq:"Perguntas",lang_label:"Idioma",
hero_tag:"O gerenciador de tarefas para Android com root.",hero_lead:"Veja tudo o que o seu celular está fazendo em tempo real: processos, CPU, GPU, memória, rede por app, bateria e temperaturas, com o visual do Gerenciador de Tarefas do Windows 11.",
cta_download:"Baixar APK",cta_source:"Código no GitHub",chip_free:"Grátis e sem anúncios",chip_access:"Root ou Shizuku",chip_android:"Android 8.0+",chip_size:"Cerca de 2 MB",
win_alt:"Ilustração da aba Desempenho do Monitor Root com um gráfico de CPU em movimento",w_perf:"Desempenho",w_live:"Demo ao vivo",w_mem:"Memória",w_disk:"Disco 0",w_cores:"8 núcleos",w_util:"% de uso",w_60:"60 segundos",w_use:"Uso",w_speed:"Velocidade",w_proc:"Processos",
f_h:"Todo o Gerenciador de Tarefas, no seu celular",f_intro:"As seções que você conhece do Windows 11, feitas para Android. Com root você vê e controla todos os processos do sistema, não só os seus apps.",
new_badge:"Novo na 4.4",f_net:"Rede por app",f_net_p:"Velocidade de download e upload de cada app em tempo real, os dados usados hoje no Wi‑Fi e nos dados móveis, e as conexões abertas: endereço, serviço e estado. No celular é uma lista simples que você ordena por velocidade, dados de hoje, conexões ou nome.",f_net_alt:"Aba Rede do Monitor Root com a velocidade, os dados de hoje e as conexões de cada app",
f1:"Processos",f1p:"Apps, processos em segundo plano e do Android com uso de CPU, memória e disco. Finalize tarefas ou ative o modo de eficiência.",
f2:"Desempenho",f2p:"Gráficos de 60 segundos de CPU (geral ou por núcleo), memória, disco, Wi‑Fi, dados móveis, GPU e temperatura.",
f3:"Monitor flutuante",f3p:"CPU, GPU, RAM, temperatura e FPS sobre qualquer app, em cinco designs. Toque duas vezes para abrir o Monitor.",
f4:"Modo jogo",f4p:"Seu perfil e o monitor flutuante começam com os seus jogos, e cada sessão é salva com FPS, temperatura e bateria.",
f5:"Bateria e energia",f5p:"Histórico de bateria das últimas 24 horas completas, tempo restante e modos de energia como no Windows 11.",
f6:"Histórico de apps",f6p:"Tempo de uso, tempo de CPU e dados por app nas últimas 24 horas, 7 ou 30 dias.",
f7:"Apps de inicialização",f7p:"Veja quais apps iniciam sozinhos quando o celular liga e desative-os.",
f8:"Detalhes",f8p:"Todos os processos por PID: prioridade, afinidade de núcleos, suspender ou finalizar a árvore inteira.",
f9:"Serviços",f9p:"Serviços do Android e dos apps, para iniciar, parar e reiniciar.",
f10:"Usuários",f10p:"Uso por usuário e perfil de trabalho.",
f11:"Alertas",f11p:"Temperatura alta, apps gastando CPU em segundo plano e limite de carga.",
f12:"Atualizações no app",f12p:"Novas versões chegam com um aviso e instalam com um toque.",
i_h:"Instale em quatro passos",i_intro:"Funciona com root (Magisk, KernelSU, APatch ou temporário) ou, sem root, com Shizuku.",
i1:"Baixe o APK",i1p:"Pelo botão acima ou pela página de Releases no GitHub.",i2:"Permita apps desconhecidos",i2p:"O Android pede uma vez, para o seu navegador ou gerenciador de arquivos.",i3:"Conecte o Monitor",i3p:"Escolha “Conectar com root” e aceite o seu gerenciador de root, ou “Conectar com Shizuku” com o Shizuku ativo.",i4:"Pronto",i4p:"As próximas versões chegam dentro do app.",
r_h:"Requisitos do sistema",r_os:"Android",r_os_v:"8.0 ou superior",r_access:"Acesso",r_access_v:"Root para todos os recursos, ou Shizuku sem root",r_chip:"Processadores",r_chip_v:"Snapdragon, MediaTek, Exynos e outros",r_size:"Tamanho",r_size_v:"Cerca de 2 MB",r_lang:"Idiomas do app",r_lang_v:"17, incluindo português, inglês, espanhol, russo, árabe, chinês e japonês",r_price:"Preço",r_price_v:"Grátis, sem anúncios, código aberto (AGPL-3.0)",
n_h:"Notas da atualização",n_all:"Todas as versões no GitHub",n_en:"As notas estão em inglês.",
q_h:"Perguntas",q1:"Funciona sem root?",a1:"Sim, com o Shizuku. O Monitor lê processos, CPU, memória, rede, armazenamento, bateria, temperaturas e FPS, e pode fechar apps. O que altera o sistema, e algumas leituras que o Android bloqueia, ainda precisam de root; o app marca isso como “Só com root”.",
q2:"Funciona com root temporário?",a2:"Sim. Funciona igual enquanto o root temporário está ativo. Esse root se perde ao reiniciar, então ative de novo depois de cada reinício.",
q3:"É grátis?",a3:"Sim. Grátis, sem anúncios, e o código está no GitHub.",
q4:"Pode danificar meu celular?",a4:"Olhar é seguro. Finalizar processos ou serviços do sistema pode reiniciar o celular, por isso o app pergunta antes.",
q5:"Ele envia meus dados para algum lugar?",a5:"Não. Tudo fica no seu celular. A única conexão é com o GitHub, para procurar uma nova versão.",
q6:"Como relato um problema?",a6:"Abra uma issue no GitHub. No app, Configurações → Sobre copia as informações do seu aparelho para o relato.",a6l:"Abrir uma issue",
foot:"Monitor Root é um projeto de kevxngg. Sem relação com a Microsoft ou a Apple.",dock_get:"Baixar",v_latest:"Última versão",v_ver:"Versão {v}"},
fr: {
title:"Monitor Root : gestionnaire des tâches pour Android rooté",nav_label:"Sections",nav_features:"Fonctions",nav_install:"Installer",nav_notes:"Nouveautés",nav_faq:"Questions",lang_label:"Langue",
hero_tag:"Le gestionnaire des tâches pour Android rooté.",hero_lead:"Voyez tout ce que fait votre téléphone en temps réel : processus, CPU, GPU, mémoire, réseau par appli, batterie et températures, avec l’apparence du Gestionnaire des tâches de Windows 11.",
cta_download:"Télécharger l’APK",cta_source:"Code sur GitHub",chip_free:"Gratuit, sans pub",chip_access:"Root ou Shizuku",chip_android:"Android 8.0+",chip_size:"Environ 2 Mo",
win_alt:"Illustration de l’onglet Performances de Monitor Root avec un graphique CPU animé",w_perf:"Performances",w_live:"Démo en direct",w_mem:"Mémoire",w_disk:"Disque 0",w_cores:"8 cœurs",w_util:"% d’utilisation",w_60:"60 secondes",w_use:"Utilisation",w_speed:"Vitesse",w_proc:"Processus",
f_h:"Tout le Gestionnaire des tâches, sur votre téléphone",f_intro:"Les sections que vous connaissez de Windows 11, conçues pour Android. Avec le root, vous voyez et contrôlez tous les processus du système, pas seulement vos applis.",
new_badge:"Nouveau en 4.4",f_net:"Réseau par appli",f_net_p:"Débit descendant et montant de chaque appli en temps réel, les données utilisées aujourd’hui en Wi‑Fi et en données mobiles, et ses connexions ouvertes : adresse, service et état. Sur téléphone, c’est une liste simple à trier par vitesse, données du jour, connexions ou nom.",f_net_alt:"Onglet Réseau de Monitor Root avec le débit, les données du jour et les connexions de chaque appli",
f1:"Processus",f1p:"Applis, processus en arrière-plan et processus Android avec leur usage CPU, mémoire et disque. Terminez des tâches ou activez le mode efficacité.",
f2:"Performances",f2p:"Graphiques de 60 secondes pour le CPU (global ou par cœur), la mémoire, le disque, le Wi‑Fi, les données mobiles, le GPU et la température.",
f3:"Moniteur flottant",f3p:"CPU, GPU, RAM, température et FPS au-dessus de n’importe quelle appli, en cinq styles. Touchez-le deux fois pour ouvrir Monitor.",
f4:"Mode jeu",f4p:"Votre profil et le moniteur flottant démarrent avec vos jeux, et chaque session est enregistrée avec ses FPS, sa température et sa batterie.",
f5:"Batterie et énergie",f5p:"Historique de batterie sur les 24 dernières heures complètes, temps restant et modes d’alimentation comme sous Windows 11.",
f6:"Historique des applis",f6p:"Temps d’utilisation, temps CPU et données par appli sur 24 heures, 7 ou 30 jours.",
f7:"Applis de démarrage",f7p:"Voyez quelles applis se lancent seules au démarrage du téléphone, et désactivez-les.",
f8:"Détails",f8p:"Tous les processus par PID : priorité, affinité des cœurs, suspendre ou terminer toute l’arborescence.",
f9:"Services",f9p:"Services Android et des applis, à démarrer, arrêter et redémarrer.",
f10:"Utilisateurs",f10p:"Consommation par utilisateur et profil professionnel.",
f11:"Alertes",f11p:"Température élevée, applis gourmandes en CPU en arrière-plan et limite de charge.",
f12:"Mises à jour dans l’appli",f12p:"Les nouvelles versions arrivent avec une alerte et s’installent en un geste.",
i_h:"Installez en quatre étapes",i_intro:"Fonctionne avec le root (Magisk, KernelSU, APatch ou temporaire) ou, sans root, avec Shizuku.",
i1:"Téléchargez l’APK",i1p:"Avec le bouton ci-dessus ou la page Releases sur GitHub.",i2:"Autorisez les applis inconnues",i2p:"Android le demande une fois, pour votre navigateur ou gestionnaire de fichiers.",i3:"Connectez Monitor",i3p:"Choisissez « Connecter avec root » et acceptez votre gestionnaire root, ou « Connecter avec Shizuku » avec Shizuku lancé.",i4:"C’est prêt",i4p:"Les prochaines versions arrivent dans l’appli.",
r_h:"Configuration requise",r_os:"Android",r_os_v:"8.0 ou plus récent",r_access:"Accès",r_access_v:"Root pour toutes les fonctions, ou Shizuku sans root",r_chip:"Processeurs",r_chip_v:"Snapdragon, MediaTek, Exynos et autres",r_size:"Taille",r_size_v:"Environ 2 Mo",r_lang:"Langues de l’appli",r_lang_v:"17, dont le français, l’anglais, l’espagnol, le russe, l’arabe, le chinois et le japonais",r_price:"Prix",r_price_v:"Gratuit, sans pub, open source (AGPL-3.0)",
n_h:"Notes de mise à jour",n_all:"Toutes les versions sur GitHub",n_en:"Les notes sont rédigées en anglais.",
q_h:"Questions",q1:"Ça marche sans root ?",a1:"Oui, avec Shizuku. Monitor lit les processus, le CPU, la mémoire, le réseau, le stockage, la batterie, les températures et les FPS, et peut fermer des applis. Ce qui modifie le système, et quelques mesures bloquées par Android, demandent toujours le root ; l’appli les marque « Root uniquement ».",
q2:"Ça marche avec un root temporaire ?",a2:"Oui. Tout fonctionne pareil tant que le root temporaire est actif. Il disparaît au redémarrage : réactivez-le après chaque redémarrage.",
q3:"C’est gratuit ?",a3:"Oui. Gratuit, sans pub, et le code est sur GitHub.",
q4:"Ça peut abîmer mon téléphone ?",a4:"Regarder est sans risque. Terminer des processus ou services système peut redémarrer le téléphone, c’est pourquoi l’appli demande d’abord.",
q5:"Mes données sont-elles envoyées quelque part ?",a5:"Non. Tout reste sur votre téléphone. La seule connexion sert à vérifier une nouvelle version sur GitHub.",
q6:"Comment signaler un problème ?",a6:"Ouvrez une issue sur GitHub. Dans l’appli, Paramètres → À propos copie les infos de votre appareil pour le rapport.",a6l:"Ouvrir une issue",
foot:"Monitor Root est un projet de kevxngg. Sans lien avec Microsoft ni Apple.",dock_get:"Obtenir",v_latest:"Dernière version",v_ver:"Version {v}"},
de: {
title:"Monitor Root: Task-Manager für gerootetes Android",nav_label:"Bereiche",nav_features:"Funktionen",nav_install:"Installieren",nav_notes:"Neuigkeiten",nav_faq:"Fragen",lang_label:"Sprache",
hero_tag:"Der Task-Manager für gerootetes Android.",hero_lead:"Sieh in Echtzeit, was dein Handy gerade tut: Prozesse, CPU, GPU, Arbeitsspeicher, Netzwerk pro App, Akku und Temperaturen, im Look des Windows‑11‑Task‑Managers.",
cta_download:"APK herunterladen",cta_source:"Code auf GitHub",chip_free:"Kostenlos, ohne Werbung",chip_access:"Root oder Shizuku",chip_android:"Android 8.0+",chip_size:"Etwa 2 MB",
win_alt:"Darstellung des Leistungs-Tabs von Monitor Root mit einem bewegten CPU-Diagramm",w_perf:"Leistung",w_live:"Live-Demo",w_mem:"Arbeitsspeicher",w_disk:"Datenträger 0",w_cores:"8 Kerne",w_util:"% Auslastung",w_60:"60 Sekunden",w_use:"Auslastung",w_speed:"Geschwindigkeit",w_proc:"Prozesse",
f_h:"Der ganze Task-Manager, auf deinem Handy",f_intro:"Die Bereiche, die du aus Windows 11 kennst, gebaut für Android. Mit Root siehst und steuerst du jeden Systemprozess, nicht nur deine Apps.",
new_badge:"Neu in 4.4",f_net:"Netzwerk pro App",f_net_p:"Download- und Upload-Geschwindigkeit jeder App in Echtzeit, die heute per WLAN und mobilen Daten verbrauchten Daten und ihre offenen Verbindungen: Adresse, Dienst und Status. Auf dem Handy eine einfache Liste, sortierbar nach Geschwindigkeit, heutigen Daten, Verbindungen oder Name.",f_net_alt:"Netzwerk-Tab von Monitor Root mit Geschwindigkeit, heutigen Daten und Verbindungen jeder App",
f1:"Prozesse",f1p:"Apps, Hintergrund- und Android-Prozesse mit CPU-, Speicher- und Datenträgernutzung. Tasks beenden oder den Effizienzmodus einschalten.",
f2:"Leistung",f2p:"60-Sekunden-Diagramme für CPU (gesamt oder pro Kern), Arbeitsspeicher, Datenträger, WLAN, mobile Daten, GPU und Temperatur.",
f3:"Schwebender Monitor",f3p:"CPU, GPU, RAM, Temperatur und FPS über jeder App, in fünf Designs. Zweimal tippen öffnet Monitor.",
f4:"Spielmodus",f4p:"Dein Profil und der schwebende Monitor starten mit deinen Spielen, und jede Sitzung wird mit FPS, Temperatur und Akku gespeichert.",
f5:"Akku und Energie",f5p:"Akkuverlauf der vollen letzten 24 Stunden, Restlaufzeit und Energiemodi wie in Windows 11.",
f6:"App-Verlauf",f6p:"Nutzungszeit, CPU-Zeit und Daten pro App über 24 Stunden, 7 oder 30 Tage.",
f7:"Autostart-Apps",f7p:"Sieh, welche Apps beim Einschalten von selbst starten, und schalte sie ab.",
f8:"Details",f8p:"Jeder Prozess nach PID: Priorität, Kernzuordnung, anhalten oder den ganzen Baum beenden.",
f9:"Dienste",f9p:"Android- und App-Dienste zum Starten, Stoppen und Neustarten.",
f10:"Benutzer",f10p:"Verbrauch pro Benutzer und Arbeitsprofil.",
f11:"Warnungen",f11p:"Hohe Temperatur, Apps mit viel CPU im Hintergrund und ein Ladelimit.",
f12:"Updates in der App",f12p:"Neue Versionen kommen mit einem Hinweis und installieren sich mit einem Tippen.",
i_h:"In vier Schritten installiert",i_intro:"Läuft mit Root (Magisk, KernelSU, APatch oder temporär) oder ohne Root mit Shizuku.",
i1:"APK herunterladen",i1p:"Über den Button oben oder die Releases-Seite auf GitHub.",i2:"Unbekannte Apps erlauben",i2p:"Android fragt einmal, für deinen Browser oder Dateimanager.",i3:"Monitor verbinden",i3p:"Wähle „Mit Root verbinden“ und bestätige deinen Root-Manager, oder „Mit Shizuku verbinden“, während Shizuku läuft.",i4:"Fertig",i4p:"Neue Versionen kommen direkt in der App.",
r_h:"Systemanforderungen",r_os:"Android",r_os_v:"8.0 oder neuer",r_access:"Zugriff",r_access_v:"Root für alle Funktionen, oder Shizuku ohne Root",r_chip:"Prozessoren",r_chip_v:"Snapdragon, MediaTek, Exynos und weitere",r_size:"Größe",r_size_v:"Etwa 2 MB",r_lang:"App-Sprachen",r_lang_v:"17, darunter Deutsch, Englisch, Spanisch, Russisch, Arabisch, Chinesisch und Japanisch",r_price:"Preis",r_price_v:"Kostenlos, ohne Werbung, Open Source (AGPL-3.0)",
n_h:"Patchnotes",n_all:"Alle Versionen auf GitHub",n_en:"Die Notizen sind auf Englisch.",
q_h:"Fragen",q1:"Geht es ohne Root?",a1:"Ja, mit Shizuku. Monitor liest Prozesse, CPU, Speicher, Netzwerk, Speicherplatz, Akku, Temperaturen und FPS und kann Apps schließen. Was das System verändert, und ein paar von Android gesperrte Werte, brauchen weiterhin Root; die App markiert sie mit „Nur mit Root“.",
q2:"Geht es mit temporärem Root?",a2:"Ja. Solange der temporäre Root aktiv ist, läuft alles gleich. Nach einem Neustart ist er weg, also danach wieder aktivieren.",
q3:"Ist es kostenlos?",a3:"Ja. Kostenlos, ohne Werbung, und der Code liegt auf GitHub.",
q4:"Kann es mein Handy beschädigen?",a4:"Anschauen ist sicher. Systemprozesse oder Dienste zu beenden kann das Handy neu starten, deshalb fragt die App vorher.",
q5:"Werden meine Daten irgendwohin gesendet?",a5:"Nein. Alles bleibt auf deinem Handy. Die einzige Verbindung geht zu GitHub, um nach neuen Versionen zu suchen.",
q6:"Wie melde ich ein Problem?",a6:"Eröffne ein Issue auf GitHub. In der App kopiert Einstellungen → Info deine Geräteinfos für den Bericht.",a6l:"Issue eröffnen",
foot:"Monitor Root ist ein Projekt von kevxngg. Keine Verbindung zu Microsoft oder Apple.",dock_get:"Laden",v_latest:"Neueste Version",v_ver:"Version {v}"},
it: {
title:"Monitor Root: gestione attività per Android con root",nav_label:"Sezioni",nav_features:"Funzioni",nav_install:"Installa",nav_notes:"Novità",nav_faq:"Domande",lang_label:"Lingua",
hero_tag:"La gestione attività per Android con root.",hero_lead:"Guarda tutto quello che fa il tuo telefono in tempo reale: processi, CPU, GPU, memoria, rete per app, batteria e temperature, con l’aspetto di Gestione attività di Windows 11.",
cta_download:"Scarica l’APK",cta_source:"Codice su GitHub",chip_free:"Gratis, senza pubblicità",chip_access:"Root o Shizuku",chip_android:"Android 8.0+",chip_size:"Circa 2 MB",
win_alt:"Illustrazione della scheda Prestazioni di Monitor Root con un grafico CPU in movimento",w_perf:"Prestazioni",w_live:"Demo dal vivo",w_mem:"Memoria",w_disk:"Disco 0",w_cores:"8 core",w_util:"% di utilizzo",w_60:"60 secondi",w_use:"Utilizzo",w_speed:"Velocità",w_proc:"Processi",
f_h:"Tutta la Gestione attività, sul tuo telefono",f_intro:"Le sezioni che conosci da Windows 11, fatte per Android. Con il root vedi e controlli ogni processo di sistema, non solo le tue app.",
new_badge:"Novità 4.4",f_net:"Rete per app",f_net_p:"Velocità di download e upload di ogni app in tempo reale, i dati usati oggi in Wi‑Fi e rete mobile e le sue connessioni aperte: indirizzo, servizio e stato. Sul telefono è un semplice elenco da ordinare per velocità, dati di oggi, connessioni o nome.",f_net_alt:"Scheda Rete di Monitor Root con velocità, dati di oggi e connessioni di ogni app",
f1:"Processi",f1p:"App, processi in background e di Android con uso di CPU, memoria e disco. Termina attività o attiva la modalità efficienza.",
f2:"Prestazioni",f2p:"Grafici di 60 secondi per CPU (totale o per core), memoria, disco, Wi‑Fi, rete mobile, GPU e temperatura.",
f3:"Monitor fluttuante",f3p:"CPU, GPU, RAM, temperatura e FPS sopra qualsiasi app, in cinque stili. Toccalo due volte per aprire Monitor.",
f4:"Modalità gioco",f4p:"Il tuo profilo e il monitor fluttuante partono con i tuoi giochi, e ogni sessione viene salvata con FPS, temperatura e batteria.",
f5:"Batteria ed energia",f5p:"Cronologia della batteria delle ultime 24 ore complete, tempo rimanente e modalità di alimentazione come in Windows 11.",
f6:"Cronologia app",f6p:"Tempo di utilizzo, tempo CPU e dati per app nelle ultime 24 ore, 7 o 30 giorni.",
f7:"App all’avvio",f7p:"Scopri quali app si avviano da sole all’accensione e disattivale.",
f8:"Dettagli",f8p:"Ogni processo per PID: priorità, affinità dei core, sospendi o termina l’intero albero.",
f9:"Servizi",f9p:"Servizi di Android e delle app, da avviare, fermare e riavviare.",
f10:"Utenti",f10p:"Consumo per utente e profilo di lavoro.",
f11:"Avvisi",f11p:"Temperatura alta, app che consumano CPU in background e limite di carica.",
f12:"Aggiornamenti nell’app",f12p:"Le nuove versioni arrivano con un avviso e si installano con un tocco.",
i_h:"Installa in quattro passi",i_intro:"Funziona con root (Magisk, KernelSU, APatch o temporaneo) o, senza root, con Shizuku.",
i1:"Scarica l’APK",i1p:"Dal pulsante qui sopra o dalla pagina Releases su GitHub.",i2:"Consenti app sconosciute",i2p:"Android lo chiede una volta, per il browser o il file manager.",i3:"Collega Monitor",i3p:"Scegli «Connetti con root» e accetta il tuo gestore root, oppure «Connetti con Shizuku» con Shizuku attivo.",i4:"Fatto",i4p:"Le prossime versioni arrivano dentro l’app.",
r_h:"Requisiti di sistema",r_os:"Android",r_os_v:"8.0 o successivo",r_access:"Accesso",r_access_v:"Root per tutte le funzioni, o Shizuku senza root",r_chip:"Processori",r_chip_v:"Snapdragon, MediaTek, Exynos e altri",r_size:"Dimensione",r_size_v:"Circa 2 MB",r_lang:"Lingue dell’app",r_lang_v:"17, tra cui italiano, inglese, spagnolo, russo, arabo, cinese e giapponese",r_price:"Prezzo",r_price_v:"Gratis, senza pubblicità, open source (AGPL-3.0)",
n_h:"Note di aggiornamento",n_all:"Tutte le versioni su GitHub",n_en:"Le note sono scritte in inglese.",
q_h:"Domande",q1:"Funziona senza root?",a1:"Sì, con Shizuku. Monitor legge processi, CPU, memoria, rete, archiviazione, batteria, temperature e FPS, e può chiudere le app. Ciò che modifica il sistema, e alcune letture bloccate da Android, richiedono ancora il root; l’app le segna come «Solo root».",
q2:"Funziona con il root temporaneo?",a2:"Sì. Funziona allo stesso modo finché il root temporaneo è attivo. Si perde al riavvio, quindi riattivalo dopo ogni riavvio.",
q3:"È gratis?",a3:"Sì. Gratis, senza pubblicità, e il codice è su GitHub.",
q4:"Può danneggiare il telefono?",a4:"Guardare è sicuro. Terminare processi o servizi di sistema può riavviare il telefono, per questo l’app chiede prima.",
q5:"Invia i miei dati da qualche parte?",a5:"No. Tutto resta sul telefono. L’unica connessione è verso GitHub, per cercare una nuova versione.",
q6:"Come segnalo un problema?",a6:"Apri una issue su GitHub. Nell’app, Impostazioni → Info copia i dati del dispositivo per la segnalazione.",a6l:"Apri una issue",
foot:"Monitor Root è un progetto di kevxngg. Non affiliato a Microsoft o Apple.",dock_get:"Scarica",v_latest:"Ultima versione",v_ver:"Versione {v}"},
ru: {
title:"Monitor Root: диспетчер задач для Android с root",nav_label:"Разделы",nav_features:"Функции",nav_install:"Установка",nav_notes:"Что нового",nav_faq:"Вопросы",lang_label:"Язык",
hero_tag:"Диспетчер задач для Android с root.",hero_lead:"Смотрите, что делает телефон, в реальном времени: процессы, ЦП, ГП, память, сеть по приложениям, батарея и температуры — в стиле Диспетчера задач Windows 11.",
cta_download:"Скачать APK",cta_source:"Код на GitHub",chip_free:"Бесплатно, без рекламы",chip_access:"Root или Shizuku",chip_android:"Android 8.0+",chip_size:"Около 2 МБ",
win_alt:"Иллюстрация вкладки «Производительность» Monitor Root с движущимся графиком ЦП",w_perf:"Производительность",w_live:"Живое демо",w_mem:"Память",w_disk:"Диск 0",w_cores:"8 ядер",w_util:"% загрузки",w_60:"60 секунд",w_use:"Загрузка",w_speed:"Частота",w_proc:"Процессы",
f_h:"Весь диспетчер задач — на вашем телефоне",f_intro:"Разделы, знакомые по Windows 11, созданные для Android. С root вы видите и управляете каждым системным процессом, а не только своими приложениями.",
new_badge:"Новое в 4.4",f_net:"Сеть по приложениям",f_net_p:"Скорость загрузки и отдачи каждого приложения в реальном времени, данные за сегодня по Wi‑Fi и мобильной сети и его открытые соединения: адрес, сервис и состояние. На телефоне это простой список с сортировкой по скорости, данным за сегодня, соединениям или имени.",f_net_alt:"Вкладка «Сеть» Monitor Root со скоростью, данными за сегодня и соединениями каждого приложения",
f1:"Процессы",f1p:"Приложения, фоновые и системные процессы с загрузкой ЦП, памяти и диска. Снимайте задачи или включайте режим эффективности.",
f2:"Производительность",f2p:"Графики за 60 секунд: ЦП (общий или по ядрам), память, диск, Wi‑Fi, мобильная сеть, ГП и температура.",
f3:"Плавающий монитор",f3p:"ЦП, ГП, ОЗУ, температура и FPS поверх любого приложения, пять дизайнов. Двойное касание открывает Monitor.",
f4:"Игровой режим",f4p:"Ваш профиль и плавающий монитор запускаются вместе с играми, а каждая сессия сохраняется с FPS, температурой и расходом батареи.",
f5:"Батарея и питание",f5p:"История батареи за полные последние 24 часа, оставшееся время и режимы питания, как в Windows 11.",
f6:"Журнал приложений",f6p:"Время работы, время ЦП и трафик по приложениям за 24 часа, 7 или 30 дней.",
f7:"Автозагрузка",f7p:"Смотрите, какие приложения запускаются сами при включении, и отключайте их.",
f8:"Подробности",f8p:"Все процессы по PID: приоритет, привязка к ядрам, приостановка или завершение всего дерева.",
f9:"Службы",f9p:"Службы Android и приложений: запуск, остановка и перезапуск.",
f10:"Пользователи",f10p:"Потребление по пользователям и рабочему профилю.",
f11:"Оповещения",f11p:"Высокая температура, приложения, нагружающие ЦП в фоне, и лимит зарядки.",
f12:"Обновления в приложении",f12p:"Новые версии приходят с уведомлением и ставятся в одно касание.",
i_h:"Установка в четыре шага",i_intro:"Работает с root (Magisk, KernelSU, APatch или временный) или без root — через Shizuku.",
i1:"Скачайте APK",i1p:"Кнопкой выше или со страницы Releases на GitHub.",i2:"Разрешите неизвестные приложения",i2p:"Android спросит один раз — для браузера или файлового менеджера.",i3:"Подключите Monitor",i3p:"Выберите «Подключить через root» и подтвердите в root-менеджере или «Подключить через Shizuku» при запущенном Shizuku.",i4:"Готово",i4p:"Новые версии приходят прямо в приложение.",
r_h:"Системные требования",r_os:"Android",r_os_v:"8.0 или новее",r_access:"Доступ",r_access_v:"Root для всех функций или Shizuku без root",r_chip:"Процессоры",r_chip_v:"Snapdragon, MediaTek, Exynos и другие",r_size:"Размер",r_size_v:"Около 2 МБ",r_lang:"Языки приложения",r_lang_v:"17, включая русский, английский, испанский, арабский, китайский, японский и корейский",r_price:"Цена",r_price_v:"Бесплатно, без рекламы, открытый код (AGPL-3.0)",
n_h:"Список изменений",n_all:"Все версии на GitHub",n_en:"Заметки написаны на английском.",
q_h:"Вопросы",q1:"Работает без root?",a1:"Да, через Shizuku. Monitor читает процессы, ЦП, память, сеть, накопитель, батарею, температуры и FPS и может закрывать приложения. Изменения системы и некоторые показатели, которые блокирует Android, по-прежнему требуют root; приложение помечает их «Только с root».",
q2:"Работает с временным root?",a2:"Да. Пока временный root активен, всё работает так же. После перезагрузки он пропадает — включите его снова.",
q3:"Это бесплатно?",a3:"Да. Бесплатно, без рекламы, а код открыт на GitHub.",
q4:"Может ли это навредить телефону?",a4:"Просмотр безопасен. Завершение системных процессов или служб может перезагрузить телефон, поэтому приложение сначала спрашивает.",
q5:"Отправляются ли мои данные куда-то?",a5:"Нет. Всё остаётся на телефоне. Единственное подключение — к GitHub, чтобы проверить новую версию.",
q6:"Как сообщить о проблеме?",a6:"Откройте issue на GitHub. В приложении «Настройки → О приложении» копирует данные устройства для отчёта.",a6l:"Открыть issue",
foot:"Monitor Root — проект kevxngg. Не связан с Microsoft или Apple.",dock_get:"Скачать",v_latest:"Последняя версия",v_ver:"Версия {v}"},
ar: {
title:"Monitor Root: مدير المهام لأندرويد مع روت",nav_label:"الأقسام",nav_features:"الميزات",nav_install:"التثبيت",nav_notes:"الجديد",nav_faq:"الأسئلة",lang_label:"اللغة",
hero_tag:"مدير المهام لأندرويد مع روت.",hero_lead:"شاهد كل ما يفعله هاتفك في الوقت الفعلي: العمليات والمعالج ومعالج الرسومات والذاكرة والشبكة لكل تطبيق والبطارية ودرجات الحرارة، بمظهر مدير المهام في Windows 11.",
cta_download:"تنزيل APK",cta_source:"الكود على GitHub",chip_free:"مجاني بلا إعلانات",chip_access:"روت أو Shizuku",chip_android:"أندرويد 8.0 أو أحدث",chip_size:"نحو 2 ميغابايت",
win_alt:"رسم توضيحي لتبويب الأداء في Monitor Root مع رسم بياني متحرك للمعالج",w_perf:"الأداء",w_live:"عرض حي",w_mem:"الذاكرة",w_disk:"القرص 0",w_cores:"8 أنوية",w_util:"% الاستخدام",w_60:"60 ثانية",w_use:"الاستخدام",w_speed:"السرعة",w_proc:"العمليات",
f_h:"مدير المهام كاملاً على هاتفك",f_intro:"الأقسام التي تعرفها من Windows 11، مصممة لأندرويد. مع الروت ترى كل عمليات النظام وتتحكم بها، لا تطبيقاتك فقط.",
new_badge:"جديد في 4.4",f_net:"الشبكة لكل تطبيق",f_net_p:"سرعة التنزيل والرفع لكل تطبيق في الوقت الفعلي، والبيانات التي استخدمها اليوم عبر Wi‑Fi وبيانات الجوال، واتصالاته المفتوحة: العنوان والخدمة والحالة. على الهاتف هي قائمة بسيطة ترتبها حسب السرعة أو بيانات اليوم أو الاتصالات أو الاسم.",f_net_alt:"تبويب الشبكة في Monitor Root مع السرعة وبيانات اليوم واتصالات كل تطبيق",
f1:"العمليات",f1p:"التطبيقات وعمليات الخلفية وعمليات أندرويد مع استخدامها للمعالج والذاكرة والقرص. أنهِ المهام أو فعّل وضع الكفاءة.",
f2:"الأداء",f2p:"رسوم بيانية لمدة 60 ثانية للمعالج (إجمالي أو لكل نواة) والذاكرة والقرص وWi‑Fi وبيانات الجوال ومعالج الرسومات ودرجة الحرارة.",
f3:"الشاشة العائمة",f3p:"المعالج ومعالج الرسومات والذاكرة والحرارة وFPS فوق أي تطبيق، بخمسة تصاميم. انقر مرتين لفتح Monitor.",
f4:"وضع الألعاب",f4p:"يبدأ ملفك الشخصي والشاشة العائمة مع ألعابك، وتُحفظ كل جلسة مع FPS والحرارة والبطارية.",
f5:"البطارية والطاقة",f5p:"سجل البطارية لآخر 24 ساعة كاملة، والوقت المتبقي، وأوضاع الطاقة كما في Windows 11.",
f6:"سجل التطبيقات",f6p:"وقت الاستخدام ووقت المعالج والبيانات لكل تطبيق خلال 24 ساعة أو 7 أو 30 يوماً.",
f7:"تطبيقات بدء التشغيل",f7p:"اعرف التطبيقات التي تعمل وحدها عند تشغيل الهاتف وأوقفها.",
f8:"التفاصيل",f8p:"كل العمليات حسب PID: الأولوية، وربط الأنوية، والإيقاف المؤقت، أو إنهاء الشجرة كاملة.",
f9:"الخدمات",f9p:"خدمات أندرويد والتطبيقات، لتشغيلها وإيقافها وإعادة تشغيلها.",
f10:"المستخدمون",f10p:"الاستهلاك لكل مستخدم وملف العمل.",
f11:"التنبيهات",f11p:"حرارة مرتفعة، وتطبيقات تستهلك المعالج في الخلفية، وحد للشحن.",
f12:"التحديثات داخل التطبيق",f12p:"تصل الإصدارات الجديدة مع تنبيه وتُثبَّت بلمسة.",
i_h:"التثبيت في أربع خطوات",i_intro:"يعمل مع الروت (Magisk أو KernelSU أو APatch أو مؤقت) أو، بدون روت، مع Shizuku.",
i1:"نزّل ملف APK",i1p:"من الزر في الأعلى أو من صفحة Releases على GitHub.",i2:"اسمح بالتطبيقات غير المعروفة",i2p:"يطلب أندرويد ذلك مرة واحدة لمتصفحك أو مدير الملفات.",i3:"اربط Monitor",i3p:"اختر «الاتصال عبر الروت» ووافق في مدير الروت، أو «الاتصال عبر Shizuku» وShizuku يعمل.",i4:"تم",i4p:"تصلك الإصدارات القادمة داخل التطبيق.",
r_h:"متطلبات النظام",r_os:"أندرويد",r_os_v:"8.0 أو أحدث",r_access:"الوصول",r_access_v:"روت لكل الميزات، أو Shizuku بدون روت",r_chip:"المعالجات",r_chip_v:"Snapdragon وMediaTek وExynos وغيرها",r_size:"الحجم",r_size_v:"نحو 2 ميغابايت",r_lang:"لغات التطبيق",r_lang_v:"17 لغة، منها العربية والإنجليزية والإسبانية والروسية والصينية واليابانية",r_price:"السعر",r_price_v:"مجاني، بلا إعلانات، مفتوح المصدر (AGPL-3.0)",
n_h:"ملاحظات التحديث",n_all:"كل الإصدارات على GitHub",n_en:"الملاحظات مكتوبة بالإنجليزية.",
q_h:"الأسئلة",q1:"هل يعمل بدون روت؟",a1:"نعم، مع Shizuku. يقرأ Monitor العمليات والمعالج والذاكرة والشبكة والتخزين والبطارية ودرجات الحرارة وFPS، ويمكنه إغلاق التطبيقات. ما يغيّر النظام، وبعض القراءات التي يمنعها أندرويد، ما زالت تحتاج إلى روت؛ ويضع التطبيق عليها علامة «روت فقط».",
q2:"هل يعمل مع الروت المؤقت؟",a2:"نعم. يعمل بالطريقة نفسها ما دام الروت المؤقت مفعلاً. يزول عند إعادة التشغيل، فأعد تفعيله بعد كل إعادة تشغيل.",
q3:"هل هو مجاني؟",a3:"نعم. مجاني، بلا إعلانات، والكود على GitHub.",
q4:"هل يمكن أن يضر هاتفي؟",a4:"المشاهدة آمنة. إنهاء عمليات النظام أو خدماته قد يعيد تشغيل الهاتف، لذلك يسألك التطبيق أولاً.",
q5:"هل يرسل بياناتي إلى أي مكان؟",a5:"لا. يبقى كل شيء على هاتفك. الاتصال الوحيد هو بـ GitHub للبحث عن إصدار جديد.",
q6:"كيف أبلّغ عن مشكلة؟",a6:"افتح بلاغاً على GitHub. في التطبيق، الإعدادات ← حول ينسخ معلومات جهازك للبلاغ.",a6l:"فتح بلاغ",
foot:"Monitor Root مشروع من kevxngg. لا علاقة له بـ Microsoft أو Apple.",dock_get:"تنزيل",v_latest:"أحدث إصدار",v_ver:"الإصدار {v}"},
hi: {
title:"Monitor Root: रूट वाले Android के लिए टास्क मैनेजर",nav_label:"सेक्शन",nav_features:"फ़ीचर",nav_install:"इंस्टॉल",nav_notes:"नया क्या है",nav_faq:"सवाल",lang_label:"भाषा",
hero_tag:"रूट वाले Android के लिए टास्क मैनेजर।",hero_lead:"देखें कि आपका फ़ोन अभी क्या कर रहा है: प्रोसेस, CPU, GPU, मेमोरी, हर ऐप का नेटवर्क, बैटरी और तापमान, Windows 11 के टास्क मैनेजर जैसे लुक में।",
cta_download:"APK डाउनलोड करें",cta_source:"GitHub पर कोड",chip_free:"मुफ़्त, बिना विज्ञापन",chip_access:"रूट या Shizuku",chip_android:"Android 8.0+",chip_size:"लगभग 2 MB",
win_alt:"Monitor Root के परफ़ॉर्मेंस टैब का चित्र, जिसमें CPU ग्राफ़ चल रहा है",w_perf:"परफ़ॉर्मेंस",w_live:"लाइव डेमो",w_mem:"मेमोरी",w_disk:"डिस्क 0",w_cores:"8 कोर",w_util:"% उपयोग",w_60:"60 सेकंड",w_use:"उपयोग",w_speed:"स्पीड",w_proc:"प्रोसेस",
f_h:"पूरा टास्क मैनेजर, आपके फ़ोन में",f_intro:"Windows 11 के जाने-पहचाने सेक्शन, Android के लिए बनाए गए। रूट के साथ आप सिस्टम के हर प्रोसेस को देख और कंट्रोल कर सकते हैं, सिर्फ़ अपने ऐप्स को नहीं।",
new_badge:"4.4 में नया",f_net:"हर ऐप का नेटवर्क",f_net_p:"हर ऐप की लाइव डाउनलोड और अपलोड स्पीड, आज Wi‑Fi और मोबाइल डेटा पर इस्तेमाल हुआ डेटा, और उसके खुले कनेक्शन: पता, सर्विस और स्थिति। फ़ोन पर यह एक आसान सूची है जिसे स्पीड, आज के डेटा, कनेक्शन या नाम से क्रम में लगा सकते हैं।",f_net_alt:"Monitor Root का नेटवर्क टैब, हर ऐप की स्पीड, आज का डेटा और कनेक्शन के साथ",
f1:"प्रोसेस",f1p:"ऐप्स, बैकग्राउंड और Android प्रोसेस, उनके CPU, मेमोरी और डिस्क उपयोग के साथ। टास्क बंद करें या एफ़िशिएंसी मोड चालू करें।",
f2:"परफ़ॉर्मेंस",f2p:"CPU (कुल या हर कोर), मेमोरी, डिस्क, Wi‑Fi, मोबाइल डेटा, GPU और तापमान के 60 सेकंड के ग्राफ़।",
f3:"फ़्लोटिंग मॉनिटर",f3p:"किसी भी ऐप के ऊपर CPU, GPU, RAM, तापमान और FPS, पाँच डिज़ाइन में। दो बार टैप करके Monitor खोलें।",
f4:"गेम मोड",f4p:"आपकी प्रोफ़ाइल और फ़्लोटिंग मॉनिटर आपके गेम के साथ शुरू होते हैं, और हर सेशन FPS, तापमान और बैटरी के साथ सेव होता है।",
f5:"बैटरी और पावर",f5p:"पूरे पिछले 24 घंटों का बैटरी इतिहास, बचा हुआ समय, और Windows 11 जैसे पावर मोड।",
f6:"ऐप इतिहास",f6p:"हर ऐप का उपयोग समय, CPU समय और डेटा, पिछले 24 घंटे, 7 या 30 दिनों का।",
f7:"स्टार्टअप ऐप्स",f7p:"देखें कि फ़ोन चालू होते ही कौन से ऐप्स अपने आप चलते हैं, और उन्हें बंद करें।",
f8:"विवरण",f8p:"PID के अनुसार हर प्रोसेस: प्राथमिकता, कोर एफ़िनिटी, रोकें या पूरी ट्री बंद करें।",
f9:"सर्विसेज़",f9p:"Android और ऐप्स की सर्विसेज़: चालू, बंद और रीस्टार्ट करें।",
f10:"उपयोगकर्ता",f10p:"हर उपयोगकर्ता और वर्क प्रोफ़ाइल का उपयोग।",
f11:"अलर्ट",f11p:"ज़्यादा तापमान, बैकग्राउंड में CPU खाने वाले ऐप्स, और चार्ज लिमिट।",
f12:"ऐप में अपडेट",f12p:"नए वर्ज़न सूचना के साथ आते हैं और एक टैप में इंस्टॉल होते हैं।",
i_h:"चार स्टेप में इंस्टॉल करें",i_intro:"रूट (Magisk, KernelSU, APatch या अस्थायी) के साथ चलता है, या बिना रूट Shizuku के साथ।",
i1:"APK डाउनलोड करें",i1p:"ऊपर दिए बटन से या GitHub के Releases पेज से।",i2:"अनजान ऐप्स की अनुमति दें",i2p:"Android एक बार पूछता है, आपके ब्राउज़र या फ़ाइल मैनेजर के लिए।",i3:"Monitor कनेक्ट करें",i3p:"“रूट से कनेक्ट करें” चुनें और अपने रूट मैनेजर में अनुमति दें, या Shizuku चालू रखकर “Shizuku से कनेक्ट करें” चुनें।",i4:"हो गया",i4p:"अगले वर्ज़न ऐप के अंदर ही आते हैं।",
r_h:"सिस्टम ज़रूरतें",r_os:"Android",r_os_v:"8.0 या नया",r_access:"एक्सेस",r_access_v:"सभी फ़ीचर के लिए रूट, या बिना रूट Shizuku",r_chip:"प्रोसेसर",r_chip_v:"Snapdragon, MediaTek, Exynos और अन्य",r_size:"साइज़",r_size_v:"लगभग 2 MB",r_lang:"ऐप की भाषाएँ",r_lang_v:"17, जिनमें अंग्रेज़ी, स्पेनिश, रूसी, अरबी, चीनी, जापानी और कोरियाई शामिल हैं",r_price:"कीमत",r_price_v:"मुफ़्त, बिना विज्ञापन, ओपन सोर्स (AGPL-3.0)",
n_h:"पैच नोट्स",n_all:"GitHub पर सभी वर्ज़न",n_en:"नोट्स अंग्रेज़ी में लिखे हैं।",
q_h:"सवाल",q1:"क्या यह बिना रूट चलता है?",a1:"हाँ, Shizuku के साथ। Monitor प्रोसेस, CPU, मेमोरी, नेटवर्क, स्टोरेज, बैटरी, तापमान और FPS पढ़ता है, और ऐप्स बंद कर सकता है। सिस्टम बदलने वाली चीज़ों और Android द्वारा रोकी गई कुछ रीडिंग के लिए अब भी रूट चाहिए; ऐप उन्हें “सिर्फ़ रूट” के रूप में दिखाता है।",
q2:"क्या यह अस्थायी रूट के साथ चलता है?",a2:"हाँ। अस्थायी रूट चालू रहने तक सब कुछ वैसे ही चलता है। रीस्टार्ट पर यह हट जाता है, इसलिए हर रीस्टार्ट के बाद इसे फिर चालू करें।",
q3:"क्या यह मुफ़्त है?",a3:"हाँ। मुफ़्त, बिना विज्ञापन, और कोड GitHub पर है।",
q4:"क्या इससे मेरा फ़ोन ख़राब हो सकता है?",a4:"देखना सुरक्षित है। सिस्टम प्रोसेस या सर्विस बंद करने से फ़ोन रीस्टार्ट हो सकता है, इसलिए ऐप पहले पूछता है।",
q5:"क्या यह मेरा डेटा कहीं भेजता है?",a5:"नहीं। सब कुछ आपके फ़ोन पर रहता है। एकमात्र कनेक्शन GitHub से है, नया वर्ज़न देखने के लिए।",
q6:"समस्या की रिपोर्ट कैसे करूँ?",a6:"GitHub पर issue खोलें। ऐप में सेटिंग्स → जानकारी आपके डिवाइस की जानकारी रिपोर्ट के लिए कॉपी करता है।",a6l:"issue खोलें",
foot:"Monitor Root, kevxngg का प्रोजेक्ट है। Microsoft या Apple से संबद्ध नहीं।",dock_get:"पाएँ",v_latest:"नया वर्ज़न",v_ver:"वर्ज़न {v}"},
id: {
title:"Monitor Root: task manager untuk Android yang di-root",nav_label:"Bagian",nav_features:"Fitur",nav_install:"Pasang",nav_notes:"Yang baru",nav_faq:"Tanya jawab",lang_label:"Bahasa",
hero_tag:"Task manager untuk Android yang di-root.",hero_lead:"Lihat semua yang sedang dilakukan ponselmu secara langsung: proses, CPU, GPU, memori, jaringan per aplikasi, baterai, dan suhu, dengan tampilan Task Manager Windows 11.",
cta_download:"Unduh APK",cta_source:"Kode di GitHub",chip_free:"Gratis, tanpa iklan",chip_access:"Root atau Shizuku",chip_android:"Android 8.0+",chip_size:"Sekitar 2 MB",
win_alt:"Ilustrasi tab Performa Monitor Root dengan grafik CPU yang bergerak",w_perf:"Performa",w_live:"Demo langsung",w_mem:"Memori",w_disk:"Disk 0",w_cores:"8 inti",w_util:"% penggunaan",w_60:"60 detik",w_use:"Penggunaan",w_speed:"Kecepatan",w_proc:"Proses",
f_h:"Seluruh Task Manager, di ponselmu",f_intro:"Bagian-bagian yang kamu kenal dari Windows 11, dibuat untuk Android. Dengan root kamu melihat dan mengendalikan setiap proses sistem, bukan hanya aplikasimu.",
new_badge:"Baru di 4.4",f_net:"Jaringan per aplikasi",f_net_p:"Kecepatan unduh dan unggah setiap aplikasi secara langsung, data yang dipakai hari ini lewat Wi‑Fi dan data seluler, serta koneksi yang terbuka: alamat, layanan, dan status. Di ponsel, ini daftar sederhana yang bisa diurutkan menurut kecepatan, data hari ini, koneksi, atau nama.",f_net_alt:"Tab Jaringan Monitor Root dengan kecepatan, data hari ini, dan koneksi setiap aplikasi",
f1:"Proses",f1p:"Aplikasi, proses latar belakang, dan proses Android dengan pemakaian CPU, memori, dan disk. Akhiri tugas atau nyalakan mode efisiensi.",
f2:"Performa",f2p:"Grafik 60 detik untuk CPU (total atau per inti), memori, disk, Wi‑Fi, data seluler, GPU, dan suhu.",
f3:"Monitor mengambang",f3p:"CPU, GPU, RAM, suhu, dan FPS di atas aplikasi apa pun, dalam lima desain. Ketuk dua kali untuk membuka Monitor.",
f4:"Mode game",f4p:"Profilmu dan monitor mengambang mulai bersama game, dan setiap sesi disimpan dengan FPS, suhu, dan baterai.",
f5:"Baterai dan daya",f5p:"Riwayat baterai 24 jam terakhir penuh, sisa waktu, dan mode daya seperti di Windows 11.",
f6:"Riwayat aplikasi",f6p:"Waktu pakai, waktu CPU, dan data per aplikasi selama 24 jam, 7, atau 30 hari.",
f7:"Aplikasi startup",f7p:"Lihat aplikasi mana yang berjalan sendiri saat ponsel menyala, lalu matikan.",
f8:"Detail",f8p:"Setiap proses menurut PID: prioritas, afinitas inti, jeda, atau akhiri seluruh pohon proses.",
f9:"Layanan",f9p:"Layanan Android dan aplikasi, untuk dijalankan, dihentikan, dan dimulai ulang.",
f10:"Pengguna",f10p:"Pemakaian per pengguna dan profil kerja.",
f11:"Peringatan",f11p:"Suhu tinggi, aplikasi yang boros CPU di latar belakang, dan batas pengisian.",
f12:"Pembaruan di aplikasi",f12p:"Versi baru datang dengan pemberitahuan dan terpasang dengan sekali ketuk.",
i_h:"Pasang dalam empat langkah",i_intro:"Berjalan dengan root (Magisk, KernelSU, APatch, atau sementara) atau, tanpa root, dengan Shizuku.",
i1:"Unduh APK",i1p:"Dari tombol di atas atau halaman Releases di GitHub.",i2:"Izinkan aplikasi tak dikenal",i2p:"Android menanyakannya sekali, untuk browser atau pengelola file.",i3:"Hubungkan Monitor",i3p:"Pilih “Hubungkan dengan root” lalu setujui di pengelola root, atau “Hubungkan dengan Shizuku” saat Shizuku berjalan.",i4:"Selesai",i4p:"Versi berikutnya datang langsung di dalam aplikasi.",
r_h:"Persyaratan sistem",r_os:"Android",r_os_v:"8.0 atau lebih baru",r_access:"Akses",r_access_v:"Root untuk semua fitur, atau Shizuku tanpa root",r_chip:"Prosesor",r_chip_v:"Snapdragon, MediaTek, Exynos, dan lainnya",r_size:"Ukuran",r_size_v:"Sekitar 2 MB",r_lang:"Bahasa aplikasi",r_lang_v:"17, termasuk Inggris, Spanyol, Rusia, Arab, Tionghoa, Jepang, dan Korea",r_price:"Harga",r_price_v:"Gratis, tanpa iklan, sumber terbuka (AGPL-3.0)",
n_h:"Catatan pembaruan",n_all:"Semua versi di GitHub",n_en:"Catatan ditulis dalam bahasa Inggris.",
q_h:"Tanya jawab",q1:"Apakah bisa tanpa root?",a1:"Bisa, dengan Shizuku. Monitor membaca proses, CPU, memori, jaringan, penyimpanan, baterai, suhu, dan FPS, serta bisa menutup aplikasi. Hal yang mengubah sistem, dan beberapa bacaan yang diblokir Android, tetap butuh root; aplikasi menandainya “Hanya root”.",
q2:"Apakah bisa dengan root sementara?",a2:"Bisa. Semua berjalan sama selama root sementara aktif. Root itu hilang saat restart, jadi aktifkan lagi setiap habis restart.",
q3:"Apakah gratis?",a3:"Ya. Gratis, tanpa iklan, dan kodenya ada di GitHub.",
q4:"Bisakah merusak ponselku?",a4:"Melihat itu aman. Mengakhiri proses atau layanan sistem bisa membuat ponsel restart, jadi aplikasi bertanya dulu.",
q5:"Apakah dataku dikirim ke suatu tempat?",a5:"Tidak. Semua tetap di ponselmu. Satu-satunya koneksi adalah ke GitHub, untuk mencari versi baru.",
q6:"Bagaimana cara melaporkan masalah?",a6:"Buka issue di GitHub. Di aplikasi, Setelan → Tentang menyalin info perangkatmu untuk laporan.",a6l:"Buka issue",
foot:"Monitor Root adalah proyek kevxngg. Tidak berafiliasi dengan Microsoft atau Apple.",dock_get:"Unduh",v_latest:"Versi terbaru",v_ver:"Versi {v}"},
zh: {
title:"Monitor Root：适用于已 Root 安卓的任务管理器",nav_label:"栏目",nav_features:"功能",nav_install:"安装",nav_notes:"更新内容",nav_faq:"常见问题",lang_label:"语言",
hero_tag:"适用于已 Root 安卓的任务管理器。",hero_lead:"实时查看手机正在做的一切：进程、CPU、GPU、内存、每个应用的网络、电池和温度，界面风格与 Windows 11 任务管理器一致。",
cta_download:"下载 APK",cta_source:"GitHub 源码",chip_free:"免费，无广告",chip_access:"Root 或 Shizuku",chip_android:"Android 8.0+",chip_size:"约 2 MB",
win_alt:"Monitor Root 性能页面示意图，CPU 图表实时滚动",w_perf:"性能",w_live:"实时演示",w_mem:"内存",w_disk:"磁盘 0",w_cores:"8 核",w_util:"% 利用率",w_60:"60 秒",w_use:"利用率",w_speed:"速度",w_proc:"进程",
f_h:"完整的任务管理器，装进你的手机",f_intro:"你熟悉的 Windows 11 各个页面，为安卓重新打造。有了 Root，你可以查看并控制每一个系统进程，而不只是自己的应用。",
new_badge:"4.4 新功能",f_net:"按应用查看网络",f_net_p:"每个应用的实时下载和上传速度、今天通过 Wi‑Fi 和移动数据用掉的流量，以及它打开的连接：地址、服务和状态。在手机上是一个简洁的列表，可按速度、今日流量、连接数或名称排序。",f_net_alt:"Monitor Root 网络页面，显示每个应用的速度、今日流量和连接",
f1:"进程",f1p:"应用、后台进程和安卓进程，以及它们的 CPU、内存和磁盘占用。可结束任务或开启效率模式。",
f2:"性能",f2p:"CPU（整体或按核心）、内存、磁盘、Wi‑Fi、移动数据、GPU 和温度的 60 秒图表。",
f3:"悬浮监视器",f3p:"在任意应用上方显示 CPU、GPU、内存、温度和 FPS，共五种样式。双击即可打开 Monitor。",
f4:"游戏模式",f4p:"你的配置和悬浮监视器随游戏一起启动，每局游戏都会保存 FPS、温度和耗电。",
f5:"电池与电源",f5p:"完整的最近 24 小时电池记录、剩余时间，以及类似 Windows 11 的电源模式。",
f6:"应用历史记录",f6p:"每个应用在 24 小时、7 天或 30 天内的使用时长、CPU 时间和流量。",
f7:"启动应用",f7p:"查看哪些应用会在开机时自行启动，并关闭它们。",
f8:"详细信息",f8p:"按 PID 列出所有进程：优先级、核心亲和性、暂停或结束整个进程树。",
f9:"服务",f9p:"安卓和应用的服务，可启动、停止和重启。",
f10:"用户",f10p:"按用户和工作资料查看占用。",
f11:"提醒",f11p:"温度过高、后台大量占用 CPU 的应用，以及充电上限。",
f12:"应用内更新",f12p:"新版本到来时会提示，点一下即可安装。",
i_h:"四步完成安装",i_intro:"支持 Root（Magisk、KernelSU、APatch 或临时 Root），没有 Root 时也可通过 Shizuku 使用。",
i1:"下载 APK",i1p:"点击上方按钮，或前往 GitHub 的 Releases 页面。",i2:"允许安装未知应用",i2p:"安卓只会询问一次，针对你的浏览器或文件管理器。",i3:"连接 Monitor",i3p:"选择“通过 Root 连接”并在 Root 管理器中授权，或在 Shizuku 运行时选择“通过 Shizuku 连接”。",i4:"完成",i4p:"以后的版本会直接在应用内推送。",
r_h:"系统要求",r_os:"Android",r_os_v:"8.0 或更高",r_access:"权限",r_access_v:"Root 可用全部功能，无 Root 可用 Shizuku",r_chip:"处理器",r_chip_v:"骁龙、联发科、Exynos 等",r_size:"大小",r_size_v:"约 2 MB",r_lang:"应用语言",r_lang_v:"17 种，包括中文、英语、西班牙语、俄语、阿拉伯语、日语和韩语",r_price:"价格",r_price_v:"免费、无广告、开源（MIT）",
n_h:"更新说明",n_all:"在 GitHub 查看所有版本",n_en:"更新说明为英文。",
q_h:"常见问题",q1:"没有 Root 能用吗？",a1:"可以，通过 Shizuku。Monitor 能读取进程、CPU、内存、网络、存储、电池、温度和 FPS，也能关闭应用。会修改系统的操作，以及少数被安卓限制的数据，仍然需要 Root；应用会标注为“仅限 Root”。",
q2:"临时 Root 能用吗？",a2:"可以。只要临时 Root 处于激活状态，一切照常。重启后它会失效，因此每次重启后需要重新开启。",
q3:"免费吗？",a3:"免费，无广告，代码公开在 GitHub。",
q4:"会损坏手机吗？",a4:"查看是安全的。结束系统进程或服务可能导致手机重启，所以应用会先询问你。",
q5:"会把我的数据发送到别处吗？",a5:"不会。所有数据都留在你的手机上。唯一的连接是访问 GitHub 检查新版本。",
q6:"如何反馈问题？",a6:"在 GitHub 上提交 issue。在应用的“设置 → 关于”中可以复制设备信息附在反馈里。",a6l:"提交 issue",
foot:"Monitor Root 是 kevxngg 的项目，与 Microsoft 和 Apple 无关。",dock_get:"下载",v_latest:"最新版本",v_ver:"版本 {v}"},
ja: {
title:"Monitor Root：root化したAndroid向けタスクマネージャー",nav_label:"セクション",nav_features:"機能",nav_install:"インストール",nav_notes:"新着情報",nav_faq:"よくある質問",lang_label:"言語",
hero_tag:"root化したAndroidのためのタスクマネージャー。",hero_lead:"スマホがいま何をしているかをリアルタイムで確認。プロセス、CPU、GPU、メモリ、アプリごとの通信、バッテリー、温度を、Windows 11 のタスクマネージャーそのままの見た目で。",
cta_download:"APK をダウンロード",cta_source:"GitHub のソース",chip_free:"無料・広告なし",chip_access:"root または Shizuku",chip_android:"Android 8.0 以上",chip_size:"約 2 MB",
win_alt:"Monitor Root のパフォーマンスタブのイラスト。CPU グラフが動いている",w_perf:"パフォーマンス",w_live:"ライブデモ",w_mem:"メモリ",w_disk:"ディスク 0",w_cores:"8 コア",w_util:"% 使用率",w_60:"60 秒",w_use:"使用率",w_speed:"速度",w_proc:"プロセス",
f_h:"タスクマネージャーのすべてを、スマホに",f_intro:"Windows 11 でおなじみの画面を Android 向けに作り直しました。root があれば、自分のアプリだけでなくシステムのすべてのプロセスを見て操作できます。",
new_badge:"4.4 の新機能",f_net:"アプリごとのネットワーク",f_net_p:"各アプリのリアルタイムのダウンロード・アップロード速度、今日 Wi‑Fi とモバイルデータで使った通信量、そして開いている接続（アドレス、サービス、状態）。スマホでは、速度・今日の通信量・接続数・名前で並べ替えられるシンプルなリストです。",f_net_alt:"Monitor Root のネットワークタブ。各アプリの速度、今日の通信量、接続を表示",
f1:"プロセス",f1p:"アプリ、バックグラウンド、Android のプロセスと、その CPU・メモリ・ディスク使用量。タスクの終了や効率モードにも対応。",
f2:"パフォーマンス",f2p:"CPU（全体またはコアごと）、メモリ、ディスク、Wi‑Fi、モバイルデータ、GPU、温度の 60 秒グラフ。",
f3:"フローティングモニター",f3p:"どのアプリの上にも CPU、GPU、RAM、温度、FPS を表示。デザインは 5 種類。ダブルタップで Monitor を開けます。",
f4:"ゲームモード",f4p:"ゲームと一緒にプロファイルとフローティングモニターが起動し、セッションごとに FPS・温度・バッテリーを記録します。",
f5:"バッテリーと電源",f5p:"直近 24 時間すべてのバッテリー履歴、残り時間、Windows 11 のような電源モード。",
f6:"アプリの履歴",f6p:"アプリごとの使用時間、CPU 時間、通信量を 24 時間・7 日・30 日で表示。",
f7:"スタートアップアプリ",f7p:"電源を入れたときに自動で起動するアプリを確認して、オフにできます。",
f8:"詳細",f8p:"PID ごとのすべてのプロセス：優先度、コアの割り当て、一時停止、プロセスツリーの終了。",
f9:"サービス",f9p:"Android とアプリのサービスを開始・停止・再起動。",
f10:"ユーザー",f10p:"ユーザーと仕事用プロファイルごとの使用量。",
f11:"アラート",f11p:"高温、バックグラウンドで CPU を使うアプリ、充電上限。",
f12:"アプリ内アップデート",f12p:"新しいバージョンは通知で届き、ワンタップでインストール。",
i_h:"4 ステップでインストール",i_intro:"root（Magisk、KernelSU、APatch、一時 root）で動作し、root がなくても Shizuku で使えます。",
i1:"APK をダウンロード",i1p:"上のボタン、または GitHub の Releases ページから。",i2:"提供元不明のアプリを許可",i2p:"ブラウザやファイルマネージャーに対して、Android が一度だけ確認します。",i3:"Monitor を接続",i3p:"「root で接続」を選んで root マネージャーで許可するか、Shizuku を起動した状態で「Shizuku で接続」を選びます。",i4:"完了",i4p:"次のバージョンからはアプリ内に届きます。",
r_h:"動作環境",r_os:"Android",r_os_v:"8.0 以降",r_access:"アクセス",r_access_v:"すべての機能には root、root なしなら Shizuku",r_chip:"プロセッサー",r_chip_v:"Snapdragon、MediaTek、Exynos など",r_size:"サイズ",r_size_v:"約 2 MB",r_lang:"アプリの言語",r_lang_v:"日本語、英語、スペイン語、ロシア語、アラビア語、中国語、韓国語など 17 言語",r_price:"価格",r_price_v:"無料、広告なし、オープンソース（MIT）",
n_h:"パッチノート",n_all:"GitHub ですべてのバージョンを見る",n_en:"ノートは英語で書かれています。",
q_h:"よくある質問",q1:"root なしでも使えますか？",a1:"はい、Shizuku で使えます。Monitor はプロセス、CPU、メモリ、ネットワーク、ストレージ、バッテリー、温度、FPS を読み取り、アプリを閉じることもできます。システムを変更する操作や、Android が制限している一部の値には引き続き root が必要で、アプリでは「root のみ」と表示されます。",
q2:"一時 root でも使えますか？",a2:"はい。一時 root が有効な間は同じように動きます。再起動すると無効になるので、再起動のたびに有効にしてください。",
q3:"無料ですか？",a3:"はい。無料で広告もなく、コードは GitHub で公開しています。",
q4:"スマホが壊れることはありますか？",a4:"見るだけなら安全です。システムのプロセスやサービスを終了するとスマホが再起動することがあるため、アプリは事前に確認します。",
q5:"データがどこかに送られますか？",a5:"いいえ。すべてスマホの中に残ります。唯一の通信は、新しいバージョンを確認するための GitHub への接続です。",
q6:"不具合はどう報告すればいいですか？",a6:"GitHub で issue を作成してください。アプリの「設定 → 情報」で端末情報をコピーして添えられます。",a6l:"issue を作成",
foot:"Monitor Root は kevxngg によるプロジェクトです。Microsoft および Apple とは関係ありません。",dock_get:"入手",v_latest:"最新バージョン",v_ver:"バージョン {v}"},
ko: {
title:"Monitor Root: 루팅된 안드로이드용 작업 관리자",nav_label:"섹션",nav_features:"기능",nav_install:"설치",nav_notes:"새 소식",nav_faq:"자주 묻는 질문",lang_label:"언어",
hero_tag:"루팅된 안드로이드를 위한 작업 관리자.",hero_lead:"휴대폰이 지금 무엇을 하는지 실시간으로 확인하세요. 프로세스, CPU, GPU, 메모리, 앱별 네트워크, 배터리, 온도를 Windows 11 작업 관리자 그대로의 모습으로 보여 줍니다.",
cta_download:"APK 다운로드",cta_source:"GitHub 소스",chip_free:"무료, 광고 없음",chip_access:"루트 또는 Shizuku",chip_android:"Android 8.0 이상",chip_size:"약 2MB",
win_alt:"CPU 그래프가 움직이는 Monitor Root 성능 탭 일러스트",w_perf:"성능",w_live:"라이브 데모",w_mem:"메모리",w_disk:"디스크 0",w_cores:"8코어",w_util:"% 사용률",w_60:"60초",w_use:"사용률",w_speed:"속도",w_proc:"프로세스",
f_h:"작업 관리자의 모든 것을 휴대폰에서",f_intro:"Windows 11에서 익숙한 화면을 안드로이드용으로 새로 만들었습니다. 루트가 있으면 내 앱뿐 아니라 모든 시스템 프로세스를 보고 제어할 수 있습니다.",
new_badge:"4.4 신기능",f_net:"앱별 네트워크",f_net_p:"앱마다 실시간 다운로드·업로드 속도, 오늘 Wi‑Fi와 모바일 데이터로 쓴 데이터, 열려 있는 연결(주소, 서비스, 상태)을 보여 줍니다. 휴대폰에서는 속도, 오늘 데이터, 연결 수, 이름으로 정렬하는 간단한 목록입니다.",f_net_alt:"앱별 속도, 오늘 데이터, 연결을 보여 주는 Monitor Root 네트워크 탭",
f1:"프로세스",f1p:"앱, 백그라운드, 안드로이드 프로세스와 각각의 CPU·메모리·디스크 사용량. 작업을 끝내거나 효율 모드를 켤 수 있습니다.",
f2:"성능",f2p:"CPU(전체 또는 코어별), 메모리, 디스크, Wi‑Fi, 모바일 데이터, GPU, 온도의 60초 그래프.",
f3:"플로팅 모니터",f3p:"어떤 앱 위에서든 CPU, GPU, RAM, 온도, FPS를 다섯 가지 디자인으로. 두 번 탭하면 Monitor가 열립니다.",
f4:"게임 모드",f4p:"게임과 함께 프로필과 플로팅 모니터가 시작되고, 세션마다 FPS·온도·배터리가 저장됩니다.",
f5:"배터리와 전원",f5p:"최근 24시간 전체의 배터리 기록, 남은 시간, Windows 11 같은 전원 모드.",
f6:"앱 기록",f6p:"앱별 사용 시간, CPU 시간, 데이터를 24시간, 7일, 30일 단위로.",
f7:"시작 앱",f7p:"휴대폰을 켤 때 스스로 실행되는 앱을 확인하고 끌 수 있습니다.",
f8:"세부 정보",f8p:"PID별 모든 프로세스: 우선순위, 코어 선호도, 일시 중지, 프로세스 트리 종료.",
f9:"서비스",f9p:"안드로이드와 앱의 서비스를 시작, 중지, 다시 시작.",
f10:"사용자",f10p:"사용자와 업무 프로필별 사용량.",
f11:"알림",f11p:"높은 온도, 백그라운드에서 CPU를 많이 쓰는 앱, 충전 제한.",
f12:"앱 내 업데이트",f12p:"새 버전은 알림으로 도착하고 한 번 탭으로 설치됩니다.",
i_h:"네 단계로 설치",i_intro:"루트(Magisk, KernelSU, APatch 또는 임시 루트)로 작동하며, 루트가 없으면 Shizuku로 사용할 수 있습니다.",
i1:"APK 다운로드",i1p:"위 버튼이나 GitHub의 Releases 페이지에서 받으세요.",i2:"출처를 알 수 없는 앱 허용",i2p:"브라우저나 파일 관리자에 대해 안드로이드가 한 번 묻습니다.",i3:"Monitor 연결",i3p:"“루트로 연결”을 고르고 루트 관리자에서 허용하거나, Shizuku가 실행 중일 때 “Shizuku로 연결”을 고르세요.",i4:"완료",i4p:"다음 버전부터는 앱 안에서 받습니다.",
r_h:"시스템 요구 사항",r_os:"Android",r_os_v:"8.0 이상",r_access:"권한",r_access_v:"모든 기능은 루트, 루트 없이는 Shizuku",r_chip:"프로세서",r_chip_v:"Snapdragon, MediaTek, Exynos 등",r_size:"크기",r_size_v:"약 2MB",r_lang:"앱 언어",r_lang_v:"한국어, 영어, 스페인어, 러시아어, 아랍어, 중국어, 일본어 등 17개",r_price:"가격",r_price_v:"무료, 광고 없음, 오픈 소스(AGPL-3.0)",
n_h:"패치 노트",n_all:"GitHub에서 모든 버전 보기",n_en:"노트는 영어로 작성되어 있습니다.",
q_h:"자주 묻는 질문",q1:"루트 없이도 되나요?",a1:"네, Shizuku로 됩니다. Monitor는 프로세스, CPU, 메모리, 네트워크, 저장공간, 배터리, 온도, FPS를 읽고 앱을 닫을 수 있습니다. 시스템을 바꾸는 기능과 안드로이드가 막아 둔 일부 값은 여전히 루트가 필요하며, 앱에서 “루트 전용”으로 표시합니다.",
q2:"임시 루트로도 되나요?",a2:"네. 임시 루트가 켜져 있는 동안은 똑같이 작동합니다. 재부팅하면 사라지므로 재부팅할 때마다 다시 켜 주세요.",
q3:"무료인가요?",a3:"네. 무료이고 광고가 없으며, 코드는 GitHub에 공개되어 있습니다.",
q4:"휴대폰이 손상될 수 있나요?",a4:"보는 것은 안전합니다. 시스템 프로세스나 서비스를 종료하면 휴대폰이 재시작될 수 있어서, 앱이 먼저 확인합니다.",
q5:"제 데이터를 어딘가로 보내나요?",a5:"아니요. 모든 것이 휴대폰에 남습니다. 유일한 연결은 새 버전을 확인하기 위한 GitHub 접속입니다.",
q6:"문제는 어떻게 신고하나요?",a6:"GitHub에 issue를 열어 주세요. 앱의 설정 → 정보에서 기기 정보를 복사해 함께 보낼 수 있습니다.",a6l:"issue 열기",
foot:"Monitor Root는 kevxngg의 프로젝트입니다. Microsoft 및 Apple과 관련이 없습니다.",dock_get:"받기",v_latest:"최신 버전",v_ver:"버전 {v}"}
  };

  var nodes = [].slice.call(document.querySelectorAll("[data-i18n]"));
  var EN = {};
  nodes.forEach(function (el) { if (!(el.dataset.i18n in EN)) EN[el.dataset.i18n] = el.textContent; });
  document.querySelectorAll("[data-i18n-label]").forEach(function (el) { EN[el.dataset.i18nLabel] = EN[el.dataset.i18nLabel] || el.getAttribute("aria-label"); });
  document.querySelectorAll("[data-i18n-alt]").forEach(function (el) { EN[el.dataset.i18nAlt] = el.getAttribute("alt"); });
  EN.title = document.title; EN.v_latest = "Latest version"; EN.v_ver = "Version {v}"; EN.lang_label = "Language";
  var KEY = "monitor-site-lang";

  function supported(code) { return code === "en" || !!T[code]; }
  function detect() {
    // ?lang=xx (old /es/ links) wins once and is remembered
    var q = /[?&]lang=([a-z]{2})/i.exec(location.search);
    if (q && history.replaceState) history.replaceState(null, "", location.pathname + location.hash);
    if (q && supported(q[1].toLowerCase())) { try { localStorage.setItem(KEY, q[1].toLowerCase()); } catch (e) {} return q[1].toLowerCase(); }
    try { var saved = localStorage.getItem(KEY); if (saved && supported(saved)) return saved; } catch (e) {}
    var list = navigator.languages && navigator.languages.length ? navigator.languages : [navigator.language || "en"];
    for (var i = 0; i < list.length; i++) {
      var base = String(list[i]).toLowerCase().split("-")[0];
      if (base === "in") base = "id";
      if (supported(base)) return base;
    }
    return "en";
  }
  var lang = detect(), version = null;
  function t(k) { return (T[lang] && T[lang][k]) || EN[k] || ""; }

  function apply() {
    var html = document.documentElement;
    html.lang = lang;
    html.dir = RTL[lang] ? "rtl" : "ltr";
    nodes.forEach(function (el) { el.textContent = t(el.dataset.i18n); });
    document.querySelectorAll("[data-i18n-label]").forEach(function (el) { el.setAttribute("aria-label", t(el.dataset.i18nLabel)); });
    document.querySelectorAll("[data-i18n-alt]").forEach(function (el) { el.setAttribute("alt", t(el.dataset.i18nAlt)); });
    document.querySelectorAll("[data-shot]").forEach(function (el) { el.setAttribute("src", SHOTS[lang] || "img/screens/network.jpg"); });
    document.querySelectorAll("[data-version]").forEach(function (el) { el.textContent = version ? t("v_ver").replace("{v}", version) : t("v_latest"); });
    var note = document.querySelector(".patch__note"); if (note) note.hidden = lang === "en";
    var cur = document.querySelector(".lang__cur"); if (cur) cur.textContent = NAMES[lang];
    var menu = document.querySelector(".lang__menu"); if (menu) menu.setAttribute("aria-label", t("lang_label"));
    document.querySelectorAll(".lang__opt").forEach(function (o) { o.setAttribute("aria-selected", String(o.dataset.lang === lang)); });
    document.title = t("title");
  }

  // Custom menu: a native <select> list can't be styled.
  var box = document.querySelector(".lang"), btn = document.getElementById("lang"), menu = box && box.querySelector(".lang__menu");
  if (box && btn && menu) {
    var check = '<svg class="lang__check" viewBox="0 0 24 24" aria-hidden="true"><path d="m5 12 5 5 9-10" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>';
    Object.keys(NAMES).forEach(function (code) {
      var li = document.createElement("li");
      li.className = "lang__opt"; li.setAttribute("role", "option"); li.dataset.lang = code; li.id = "lang-" + code;
      li.innerHTML = '<span class="lang__code"></span><span class="lang__name"><span></span>' + (code === "en" ? "" : '<small lang="en" dir="ltr"></small>') + "</span>" + check;
      li.querySelector(".lang__code").textContent = code;
      var nm = li.querySelector(".lang__name > span"); nm.textContent = NAMES[code]; nm.lang = code; if (RTL[code]) nm.dir = "rtl";
      var sm = li.querySelector("small"); if (sm) sm.textContent = EN_NAMES[code];
      menu.appendChild(li);
    });
    var opts = [].slice.call(menu.children), active = -1, hideTimer;
    function setActive(i) {
      active = (i + opts.length) % opts.length;
      opts.forEach(function (o, k) { o.classList.toggle("is-active", k === active); });
      opts[active].scrollIntoView({ block: "nearest" });
      menu.setAttribute("aria-activedescendant", opts[active].id);
    }
    function open() {
      clearTimeout(hideTimer); menu.hidden = false; void menu.offsetWidth;
      box.classList.add("is-open"); btn.setAttribute("aria-expanded", "true");
      setActive(opts.findIndex(function (o) { return o.dataset.lang === lang; }));
      menu.focus({ preventScroll: true });
    }
    function close(focusBtn) {
      if (!box.classList.contains("is-open")) return;
      box.classList.remove("is-open"); clearTimeout(hideTimer);
      hideTimer = setTimeout(function () { menu.hidden = true; }, 200);
      btn.setAttribute("aria-expanded", "false");
      opts.forEach(function (o) { o.classList.remove("is-active"); });
      if (focusBtn) btn.focus();
    }
    function choose(code) { lang = code; try { localStorage.setItem(KEY, lang); } catch (e) {} apply(); close(true); }
    btn.addEventListener("click", function () { box.classList.contains("is-open") ? close() : open(); });
    btn.addEventListener("keydown", function (e) { if (e.key === "ArrowDown" || e.key === "ArrowUp") { e.preventDefault(); open(); } });
    menu.addEventListener("click", function (e) { var o = e.target.closest(".lang__opt"); if (o) choose(o.dataset.lang); });
    menu.addEventListener("keydown", function (e) {
      if (e.key === "ArrowDown") { e.preventDefault(); setActive(active + 1); }
      else if (e.key === "ArrowUp") { e.preventDefault(); setActive(active - 1); }
      else if (e.key === "Home") { e.preventDefault(); setActive(0); }
      else if (e.key === "End") { e.preventDefault(); setActive(opts.length - 1); }
      else if (e.key === "Enter" || e.key === " ") { e.preventDefault(); if (active >= 0) choose(opts[active].dataset.lang); }
      else if (e.key === "Escape" || e.key === "Tab") close(e.key === "Escape");
    });
    document.addEventListener("pointerdown", function (e) { if (!box.contains(e.target)) close(); });
  }
  window.SiteI18n = { setVersion: function (v) { version = v; apply(); }, t: t };
  apply();
})();
