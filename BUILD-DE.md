# AdxiS Utilitys – selbst kompilieren

## Voraussetzungen
- Java Development Kit (JDK) 21
- Internetverbindung beim ersten Build (Gradle und Minecraft/Fabric-Abhängigkeiten werden heruntergeladen)
- Windows: PowerShell oder Eingabeaufforderung

## Windows
1. ZIP vollständig in einen normalen Ordner entpacken.
2. In diesem Ordner die Adressleiste des Explorers anklicken, `cmd` eingeben und Enter drücken.
3. Ausführen:

   ```bat
   gradlew.bat build
   ```

4. Wenn der Build erfolgreich ist, liegt die Mod-JAR hier:

   `build\libs\adxis-utilitys-1.0.0.jar`

5. Die JAR in den `mods`-Ordner deiner Fabric-Installation für Minecraft 1.21.11 kopieren. Fabric API muss ebenfalls installiert sein.

## Linux / macOS
Im Projektordner ausführen:

```bash
chmod +x gradlew
./gradlew build
```

Die fertige JAR liegt danach in `build/libs/`.

## Häufige Probleme
- `JAVA_HOME` oder Java-Version: sicherstellen, dass `java -version` Java 21 anzeigt.
- Download-/Netzwerkfehler: Internetzugang erlauben und `gradlew.bat build` erneut ausführen.
- Kompilierungsfehler: den kompletten ersten Fehlerblock aus dem Terminal sichern; nicht nur die letzte Zeile.

Hinweis: Der Build wurde in der Erstellungsumgebung nicht erfolgreich ausgeführt, weil dort kein Netzwerkzugriff auf services.gradle.org verfügbar war. Daher ist die JAR hier nicht als erfolgreich getestet bestätigt.
