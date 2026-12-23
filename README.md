# Operacje płytowe

Symulator obsługi samolotów na płycie lotniska (Java 21, JavaFX, Maven).

## Uruchomienie

1. W IntelliJ: **File → Open**, wybierz `project/pom.xml`, potem **Open as Project**.
2. Ustaw JDK 21 lub nowsze i poczekaj na pobranie bibliotek.
3. Uruchom klasę `lotnisko.gui.Launcher`.

## Etapy

Najpierw powstał prototyp całości (gałąź `gowno`). Na gałęzi `etapy` projekt jest składany po kolei.

| Etap | Co wchodzi | Najważniejsze klasy | Stan |
|---|---|---|---|
| 1. Mapa płyty | pas startowy, drogi, stanowiska i wyznaczanie najkrótszej trasy | `AirportMap`, `Road`, `Node`, `MapView` | w planie |
| 2. Symulacja | samoloty lądują i odlatują, a pojazdy obsługują je według planu | `Simulation`, `Scheduler`, `ServicePlan`, `Vehicle` | w planie |
| 3. Logowanie i koordynator | konta, panel koordynatora płyty, statystyki opóźnień | `LoginService`, `CoordinatorPanel`, `Statistics` | w planie |
| 4. Technik i usterki | panel operatora, zgłaszanie usterek, wysyłanie ekip technicznych | `OperatorPanel`, `RepairService`, `ServiceCar` | w planie |
| 5. Służby bezpieczeństwa | zagrożenia na drogach, blokady i wznowienie po kontroli | `SafetyPanel`, `Incident`, `Restrictable` | w planie |
| 6. Pogoda i ruch | panel symulatora, pogoda, odladzanie, tempo symulacji | `EnvironmentPanel`, `Weather`, `EnvironmentSimulator` | w planie |
