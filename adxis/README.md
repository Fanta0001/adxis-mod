# adxi´s utility´s (Fabric, Minecraft 1.21.11)

ESP für Spieler und Mobs mit Click-GUI. Menü: **Rechte Umschalttaste**
(änderbar unter Optionen > Steuerung > Tastenbelegung).

Hinweis: ESP gilt auf den meisten Servern als Cheat und führt zum Bann.
Nutze die Mod im Einzelspieler oder auf Servern, die sie erlauben.

## Unter Windows kompilieren
1. JDK 21 (64 Bit) installieren, z. B. Eclipse Temurin von adoptium.net.
   Im Installer "JAVA_HOME setzen" und "zum PATH hinzufügen" aktivieren.
2. ZIP entpacken, z. B. nach `C:\mods\adxis`.
3. Im Ordner mit `gradlew.bat` in die Adresszeile des Explorers `cmd` eingeben, Enter.
4. `java -version` muss 21 anzeigen.
5. `gradlew.bat build` ausführen (beim ersten Mal mit Internet, dauert einige Minuten).

## Ergebnis
`build\libs\adxis-utilitys-1.0.0.jar` (NICHT die Datei mit `-sources`).

## Installieren
1. Fabric Loader für 1.21.11 installieren (fabricmc.net/use).
2. Fabric API für 1.21.11 herunterladen.
3. Beide JARs (Mod und Fabric API) nach `%appdata%\.minecraft\mods` kopieren.
4. Im Launcher das Fabric-Profil starten.

Einstellungen: `%appdata%\.minecraft\config\adxis-utilitys.json`

## Grenzen
- Angezeigt wird nur, was der Server an den Client sendet. Große Reichweiten
  bringen deshalb oft nichts.
- Mob-Boxen zeigen die Entfernung, Namen gibt es nur bei Spielern.
- Sodium: keine Mixins, kein Eingriff ins Chunk-Rendering. Mit Iris-Shadern
  kann die Darstellung abweichen.
