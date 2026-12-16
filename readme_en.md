# YMTR Companion — the YMTR transit app for MCPhone

<p align="center">
  <img src="docs/assets/logo_nanobanana.png" alt="YMTR Companion: a light rail train and track on a phone screen" width="420">
</p>

Check and top up your **Yomi's Minecraft Transit Railway (YMTR)** balance, browse routes and stations, plan trips, and view the server's live arrival predictions and trains in service — all from MCPhone.

## Version and installation

- The current release is **1.0.3**: live arrivals now round down the same way as the YMTR PIDS and add an "under 1 min" range; `||` notes in route names are supported; balance, arrival, and train information refresh silently and update the screen only when values change. It includes the icons and packaging updates from 1.0.2 and all fixes from 1.0.1. Please use 1.0.3.
- Minecraft **1.20.1**, Java 17.
- **Forge 47.4+** or **Fabric** (Fabric Loader 0.16.14+, Fabric API 0.92.2+1.20.1).
- MCPhone **1.12.1** and YMTR **1.20.1-3.6.7 (preview)**.
- **Install this add-on on both the client and the server**: balances, live arrivals, and trains in service are provided by the server. In single-player worlds, the game's built-in server handles this. MCPhone itself also has to be installed on both sides.

Choose the JAR for your loader from [Releases](../../releases) and put it in `mods/` together with MCPhone and YMTR. Fabric also needs Fabric API; on Forge, install Architectury API as required by YMTR.

When YMTR is not installed (including when only vanilla MTR is installed), this app does not appear in MCPhone; the add-on does not prevent the game or a dedicated server from starting. When the server does not have the add-on installed, routes and stations can still be queried from data already synced by YMTR, while the balance and live sections are shown as unavailable.

## Features

### Balance and top-up

The balance directly uses YMTR's own `mtr_balance` scoreboard objective. It is the same money used by YMTR's gate balance checks, entry and exit fares, fines, and physical ticket machines, not a separate wallet created by the add-on.

On the app's "Top up balance" page, choose an emerald package. The packages are the same as at YMTR ticket machines:

| Emeralds | Amount credited |
|---:|---:|
| 1 | 10 |
| 2 | 22 |
| 4 | 48 |
| 8 | 104 |
| 16 | 224 |
| 32 | 480 |
| 64 | 1024 |
| 128 | 2176 |
| 256 | 4608 |
| 512 | 9728 |

The server checks the selected package, the actual number of emeralds in the inventory, and whether the balance would exceed the `int` limit, then removes the emeralds and adds the credit to the same scoreboard value on the same server thread. The balance can be negative (for example, from YMTR fines); if it is still negative after a top-up, you still cannot enter a station.

Top-ups are not retried automatically. If the connection drops, reopen the balance page to check the server's actual balance before deciding whether to try again. Administrators can still adjust the same balance with vanilla commands, for example:

```
/scoreboard players add <player> mtr_balance 100
```

### Routes and stations

Non-hidden routes and stations in the current dimension come from the static data YMTR has already synced to the client, so lists and planning do not rely on extra fetching or a web dashboard.

- Routes can be searched by name, number, or note; details include the transport mode, color, direction, and complete stop sequence. The note after the first `||` in a YMTR route name (for example, up/down direction, short-turn service, or express) is displayed as separate secondary information and included in search, rather than being cut off or showing the vertical bars raw. Loop routes cycle in the order stored by YMTR; locations passed without stopping are marked, and you cannot board, alight, or transfer there.
- Stations can be searched by name; details show the fare zone, routes serving the station, available transfer directions, and adjacent stations.
- Platforms within the same station and station areas explicitly connected by YMTR can be used for transfers; two stations that are only geographically close are not linked. Planning starts at the chosen station and ends at the chosen station; connected station areas serve only as transfer points between two ride legs and do not quietly add unshown walking. When transferring to another route, you can choose either of its directions; to travel the opposite way on the same route, choose the new direction at the transfer station rather than making a route by "riding past and doubling back".

### Live arrivals and trains in service

"Live" means the YMTR server's current simulation and predicted arrival data, not a screenshot of a web page, and it does not promise real-world precision.

- The station page's "Live arrivals" shows the next batch of arrivals calculated by YMTR: route, direction, platform, number of cars, and time remaining, including services whose next stop is the route's terminus. The same data is also used by YMTR's passenger displays; stops, holding, and similar factors are already included in YMTR's estimates. The countdown is first rounded down to whole seconds and then to whole minutes: under 30 seconds shows "Arriving soon", 30–59 seconds shows "under 1 min", and only from 60 seconds onward does it show "about N min"; after arrival it shows "At platform".
- The route page's "Trains in service" shows trains still on the route whose next stop is a platform where passengers can board, along with that station, platform, number of cars, and operating status (Moving, Stopped, Manual driving, or Held by dispatch). It skips pass-through points and places where this train does not stop, and reports the actual passenger stop after them; trains that are stabled in the depot, shunting, or have no subsequent passenger stop are not shown.
- While a page is displayed, it polls in the background about every 3 seconds (the balance about every 2 seconds). When content is already shown, the old text does not first turn into "…" or "Loading…" during a refresh; the balance or list is replaced only when it actually changes, and responses with identical content do not rewrite the displayed values. If a refresh fails, the last data is kept and "This data may be stale" is shown; old results are not used after reconnecting, changing dimensions, or switching targets. When there are no trains, it shows "No live predictions"; this does not mean the station or route does not exist.

Live data comes from the YMTR object actually running on the server, not from client-side animation interpolation. The current version **does not draw a train position map**.

### Trip planning

After you choose an origin and destination, the add-on plans on the route graph of the current dimension:

- **Recommended**: 2 minutes for each stop-to-stop interval traveled and 5 minutes for each transfer; the option with the shorter estimated time is chosen.
- **Fewest transfers**: compare the number of transfers first, then the number of stops passed.

This is a static route estimate and does not include waiting, timetables, delays, or whether trains are currently in service. Live information is shown separately on station pages; any leg in the plan can be tapped to open the live arrivals page for its boarding station.

Trip planning does not connect stations that are only close enough to walk between but have no YMTR connection, nor does it create fake rideable routes through pass-through points, platforms missing from a route, or same-named IDs across dimensions.

## Building from source

Fabric and Forge are two separate Gradle projects. Building requires Java 21 to run Gradle; the compilation target is Java 17.

```powershell
cd fabric
.\gradlew.bat test build

cd ..\forge
.\gradlew.bat test build
```

Artifacts are in each project's `build/libs/`. Domain and protocol tests are in `core/src/test/java` and `common/src/test/java`, and both projects run them. The release JARs in `libs/` are build-time dependencies (one Fabric and one Forge copy each of MCPhone 1.12.1 and YMTR 3.6.7); the add-on does not bundle them into its own JAR; at runtime, the mod loader loads the installed versions. ForgeGradle uses the same set of JARs in `localrepo/` for remapping; `libs/rhino-1.9.1-mcphone.2.jar` is the development-server runtime library extracted from the MCPhone release, used only for `runServer` smoke tests, and does not go into the add-on JAR. Forge's MCP step needs JDK 17 on the local machine; other steps can launch Gradle with a newer JDK.

Icons are stored in the repository as finished PNGs; the build does not need Python or any image generation step.

The two loader projects share:

- `core/`: Minecraft-independent numeric values, top-up packages, the static route model, planning, and live data models;
- `common/`: the MCPhone app and phone pages, the YMTR adapter, protocols, and server-side balance, arrivals, and trains-in-service logic;
- `fabric/`, `forge/`: each project's minimal entry point, network registration, and resources.

## Icon assets

- `docs/assets/logo_nanobanana.png`: the README cover image, shown only in documentation and not included in the mod JAR.
- `common/src/main/resources/assets/ymtrphone/textures/app/transit.png`: the finished PNG with a transparent background (a Python-generated draft), shared by the MCPhone app and the Fabric and Forge mod lists, and shipped with the package.

## Known limitations

- Requires YMTR's server to actually be running trains; when no trains are running or the live service is unavailable, no services are fabricated from the static station table.
- Planning is an estimate on a transfer graph, not a path search through YMTR's timetable; trains whose live route or status cannot be found are skipped, and their positions are never guessed.
- Persistence of balances, charges, and world saves is handled by YMTR and the vanilla scoreboard. The add-on does not keep a second balance record.
- Only the dimension the player is currently in is queried; no cross-dimension routes or route maps are provided.
- Only the Forge and Fabric targets for Minecraft 1.20.1 are supported.

## License

The add-on's code is licensed under **GPL-3.0-or-later**. YMTR is a mixed-license project containing parts originating from MIT-licensed sources and original parts under GPL-3.0-or-later; this repository retains the corresponding notices, see `LICENSE` and `LICENSE-YMTR-MIT`. MCPhone's API is MIT-licensed; see its repository for details. This add-on is not officially affiliated with or endorsed by MCPhone, YMTR, or the Minecraft Transit Railway project.
