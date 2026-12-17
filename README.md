# Java Chess AI mit Multiplayer

Java Chess AI ist ein Schachspiel mit grafischer Oberfläche in JavaFX. Du kannst gegen den Computer spielen, zu zweit an einem Rechner spielen oder einen Freund über das Netzwerk verbinden. Das Spiel markiert die legalen Ziele der ausgewählten Figur und zeigt den Spielstatus und den Zugverlauf an.

## Voraussetzungen

- Java Development Kit (JDK) 21 oder neuer
- Apache Maven
- Für den Start per Schaltfläche in VS Code die Erweiterung **Code Runner** und die Projekteinstellung `.vscode/settings.json`

Lege die Java-Dateien und die `pom.xml` in denselben Projektordner. Verwende die Dateinamen aus der Tabelle unter **Projektstruktur**, auch wenn beim Download eine Nummer wie `(1)` angehängt wurde.

## Spiel starten

### In VS Code

Öffne über **Datei → Ordner öffnen** den Ordner mit der `pom.xml`. Öffne darin `ChessApp.java` und klicke oben rechts auf **Run Code**. Die Projekteinstellung startet Maven für das gesamte Schachspiel. Auf dem Mac geht das auch mit **Control + Wahltaste + N**.

### Im Terminal

Führe im Ordner mit der `pom.xml` diesen Befehl aus.

```sh
mvn javafx:run
```

Auf einem Mac mit installiertem JDK 23 kannst du diese Java-Version gezielt auswählen.

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 23) mvn javafx:run
```

## Spielmodi

| Auswahl im Spiel | Funktion |
| --- | --- |
| **Play against computer** | Du spielst Weiß gegen die Schach-KI. |
| **Two players** | Zwei Personen ziehen abwechselnd am selben Rechner. |
| **Play over network** | Zwei Personen spielen an getrennten Rechnern. Die Züge werden direkt über TCP übertragen. |

Die Schach-KI nutzt die Negamax-Variante des Minimax-Algorithmus mit Alpha-Beta-Suche. Sie sucht standardmäßig drei Halbzüge tief und bewertet unter anderem den Materialwert und die Stellung von Bauern und Springern.

## Über das Netzwerk spielen

1. Startet auf beiden Rechnern dieselbe Projektversion und wählt **Play over network**. Verbindet die Rechner mit demselben lokalen Netzwerk. Für unterschiedliche Standorte könnt ihr dasselbe private VPN verwenden.
2. Der Gastgeber klickt auf **Host** und teilt die angezeigte IP-Adresse und den Port. Bei einem VPN verwendet ihr die VPN-Adresse des Gastgebers. Der Standardport ist `5050`.
3. Der Mitspieler trägt die Adresse bei **Host IP address** sowie denselben Port ein und klickt auf **Join**.
4. Der Gastgeber spielt Weiß und beginnt. Der Mitspieler sieht das Brett aus der schwarzen Perspektive. Züge erscheinen in beiden Fenstern.

Für eine neue Partie klickt auf **Disconnect** und verbindet euch erneut. Zum Testen auf einem Rechner startet das Spiel zweimal und verwendet `127.0.0.1` als Adresse des Gastgebers.

## Projektstruktur

| Datei | Aufgabe |
| --- | --- |
| `ChessApp.java` | Startpunkt der Anwendung. Zeigt das Brett, die Spielmodi und den Zugverlauf an. |
| `ChessAI.java` | Bewertet Stellungen und wählt den nächsten Computerzug. |
| `ChessService.java` | Verwaltet den Spielstand und nutzt `chesslib` für legale Züge und das Spielergebnis. |
| `ChessConnection.java` | Stellt die Verbindung zwischen zwei Spielern her und überträgt die Züge. |
| `pom.xml` | Konfiguriert den Build, JavaFX und die Abhängigkeiten. |
| `.vscode/settings.json` | Richtet **Run Code** für den Start über Maven ein. |

Maven erzeugt die kompilierten `.class`-Dateien im Ordner `target/`.
