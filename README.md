# Operacje płytowe

Symulator obsługi samolotów na płycie lotniska (Java 21, JavaFX, Maven).

## Uruchomienie

Program można uruchomić od etapu 2.

1. W IntelliJ: **File → Open**, wybierz `project/pom.xml`, potem **Open as Project**.
2. Ustaw JDK 21 lub nowsze i poczekaj na pobranie bibliotek.
3. Uruchom klasę `lotnisko.gui.Launcher`.

## Etapy

Najpierw powstał prototyp całości (gałąź `gowno`). Na gałęzi `etapy` projekt jest składany po kolei.

| Etap | Co wchodzi | Najważniejsze pliki | Stan |
|---|---|---|---|
| 1. Wygląd okien | pliki FXML wszystkich okien, jeszcze bez kodu Java | `resources/lotnisko/fxml` | gotowe |
| 2. Mapa i symulacja | mapa płyty, wyznaczanie tras, samoloty i pojazdy | `AirportMap`, `Simulation`, `Scheduler`, `Vehicle` | gotowe |
| 3. Logowanie i koordynator | konta, panel koordynatora płyty, statystyki opóźnień | `LoginService`, `CoordinatorPanel`, `Statistics` | gotowe |
| 4. Technik i usterki | panel operatora, zgłaszanie usterek, wysyłanie ekip technicznych | `OperatorPanel`, `RepairService`, `ServiceCar` | w planie |
| 5. Służby bezpieczeństwa | zagrożenia na drogach, blokady i wznowienie po kontroli | `SafetyPanel`, `Incident`, `Restrictable` | w planie |
| 6. Pogoda i ruch | panel symulatora, pogoda, odladzanie, tempo symulacji | `EnvironmentPanel`, `Weather`, `EnvironmentSimulator` | w planie |

## Konta demonstracyjne

Loginy i hasła są w pliku `project/src/main/resources/lotnisko/konta.csv`. Można je też kliknąć na ekranie logowania.
