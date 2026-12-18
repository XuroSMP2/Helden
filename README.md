# MinecraftVillain

Paper-Plugin für Minecraft 1.21+ mit Helden 1 (Classic), Helden 2 (Link Heart) und Helden 3 (Headhunt & Bounty).

## Bauen und installieren

Voraussetzungen: Java 21 (JDK), Maven, ein Paper-Server ab 1.21.

```bash
git clone https://github.com/XuroSMP2/Helden.git
cd Helden
mvn package
```

1. `target/MinecraftVillain-1.0.0.jar` in den Ordner `plugins/` des Servers kopieren.
2. Server neu starten (kein `/reload`).
3. Die Dateien liegen danach in `plugins/MinecraftVillain/` (`config.yml`, `data.yml`).

Das Plugin nutzt Paper-Funktionen. Auf reinem Spigot oder CraftBukkit läuft es nicht.

## Modus wechseln

Im Spiel: `/helden mode 1`, `/helden mode 2` oder `/helden mode 3` (oder per `/panel`).
In der Config: `mode: HELDEN1 | HELDEN2 | HELDEN3`, danach `/helden reload`.

## Befehle

| Befehl | Recht | Wirkung |
|---|---|---|
| `/helden info` | play | Herzen, Modus, Ziel, Link-Partner |
| `/helden list` | play | alle Spieler mit Status |
| `/helden headhunt` | play | eigenes Ziel |
| `/helden time` | play | restliche Spielzeit |
| `/helden start [confirm]` | admin | Start und Reset (Herzen, Links, Ziele, Spielzeit) |
| `/helden stop` / `resume` | admin | pausieren / fortsetzen |
| `/helden sethearts <Spieler> <Anzahl>` | admin | Herzen setzen |
| `/helden revive <Spieler>` | admin | mit 3 Herzen zurückholen |
| `/helden link <A> <B>` / `unlink <A>` | admin | Helden 2 |
| `/helden setheadhunt <Jäger> <Ziel>` | admin | Helden 3 |
| `/helden mode <1\|2\|3>` | admin | Modus |
| `/helden playtime <on\|off>` | admin | Zeitlimit |
| `/helden givecrown <Spieler>` | admin | Krone vergeben |
| `/helden give <item> <Spieler>` | admin | beliebiges Item vergeben |
| `/helden reload` | admin | Config neu laden |
| `/rucksack geben <Spieler>` | admin | Rucksack vergeben |
| `/panel` | admin | Admin-GUI |

`helden.admin` haben standardmäßig Ops, `helden.play` alle. `helden.playtime.bypass` hebt das Zeitlimit für einzelne Spieler auf.

## Rezepte

`.` = leer

| Item | Oben | Mitte | Unten |
|---|---|---|---|
| Rucksack | Leder Leder Leder | Leder Kiste Leder | Leder Leder Leder |
| Greifhaken | Eisen . Eisen | . Faden . | . Eisen . |
| Soul Amulet | Diamant Goldblock Diamant | Goldblock Netherstern Goldblock | Diamant Goldblock Diamant |
| Soul Stealer | Diamantblock Netherstern Diamantblock | . Netheritschwert . | Diamantblock . Diamantblock |
| Life Saver | Goldapfel x3 | Goldapfel Totem Goldapfel | Goldapfel x3 |

Krone: nur per Befehl. Broken Soul Amulet: Drop von Warden, Wither, Großem Wächter und Enderdrache (Chancen in der Config).

## Regel-Details

- `/helden start` setzt Links zurück: in Helden 2 also **erst starten, dann verlinken**.
- Helden 2: Stirbt ein Partner, verlieren beide ein Herz, auch bei PvE (`helden2.linked_death_always_costs_heart`). Ein Offline-Partner verliert nichts (`helden2.offline_partner_loses_heart`).
- Life Saver: rettet das Herz, die Items landen trotzdem im Kopf.
- Combat-Log: Herz weg, Items in einen Kopf, Respawn beim nächsten Join. Kicks durch Admins oder Plugins zählen nicht.
- Läuft die Spielzeit im Kampf ab, wird erst nach dem Kampf gekickt. Ausgeschiedene Zuschauer haben kein Limit.
- Die Items nutzen CustomModelData 1001-1007, ein Resourcepack ist optional.

## Testen

Am besten mit zwei Accounts auf einem lokalen Testserver (bei `online-mode=false` nur lokal und nie öffentlich).

1. `op <Name>` in der Konsole, dann `/helden start` und `/helden playtime off`. Beide haben 3 Herzen.
2. **PvE:** `/kill` oder Sturz. Kein Herzverlust.
3. **PvP:** Spieler B töten. B hat 2 Herzen, am Todesort steht ein Kopf, Rechtsklick gibt die Items.
4. **Combat-Log:** B schlagen, B trennt die Verbindung. Broadcast, beim Rejoin ein Herz weniger.
5. **Ausscheiden:** `/helden sethearts B 1`, B töten. B ist Zuschauer. Dann `/helden revive B`.
6. **Items:** `/helden give greifhaken A` (ebenso `rucksack`, `soul_amulet`, `broken_amulet`, `soul_stealer`, `krone`, `life_saver`). Rezepte an der Werkbank prüfen.
7. **Helden 2:** `/helden mode 2`, `/helden link A B`. Schaden an A trifft auch B.
8. **Helden 3:** `/helden mode 3`, `/helden headhunt`, Ziel töten (+1 Herz bis maximal 4).
9. **Zeitlimit:** `daily_playtime_minutes: 1`, `/helden reload`, `/helden playtime on`. Test-Accounts ohne Bypass werden nach einer Minute gekickt.
10. **Persistenz:** Server neu starten, `/helden list` und Rucksack-Inhalt prüfen.
