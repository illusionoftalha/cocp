# Crime of Circuit

A Java desktop mystery game built with Maven and NetBeans.

## Run

1. Install JDK 17 or newer and NetBeans with Maven support.
2. Open the folder containing `pom.xml` in NetBeans.
3. Follow the hardware setup in [README.txt](README.txt), then run the project with F6.

The game requires Windows and an Arduino UNO for normal play. Keep the
`assets` folder beside `pom.xml`.

## Build

With Maven installed, run `mvn clean package` from this directory.
Local saves are created in `data/` and are excluded from Git.

Asset terms are in [assets/MODEL-LICENSE.txt](assets/MODEL-LICENSE.txt)
and [assets/audio/LICENSE.txt](assets/audio/LICENSE.txt).

## Team contributions

| Member | Contribution |
| --- | --- |
| Bareera Khan (26SP-016-SE) | Developed the bridge connecting the Java code, Arduino, and breadboard. |
| Anousha Salman (26SP-007-SE) | Developed the GUI, including game screens, menus, and visual interactions. |
| Talha Bin Khalid (26SP-040-SE) | Developed supporting Java classes for game state, data management, and core program operations. |
