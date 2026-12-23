CoCP NetBeans

Requirements
  Windows, NetBeans with Java/Maven support, JDK 17 or newer, and an Arduino UNO.
  The Windows PowerShell serial helper is included in the Java resources.

First setup
  1. Open Arduino/CoCP-Breadboard-Logic/CoCP-Breadboard-Logic.ino in Arduino IDE.
  2. Upload it to the UNO. Close Serial Monitor and Serial Plotter.
  3. Connect the UNO to the breadboard as listed below.
  4. In NetBeans, choose File > Open Project and select this folder (the one
     containing pom.xml). Run Project (F6).

The game detects a single COM port automatically. If several ports exist,
select the UNO when prompted. The first connection can take up to a minute.
If needed, set the Java system property cocp.arduino.port to COM5 in the
NetBeans run configuration. Close other programs using the serial port.

Breadboard connections
  UNO D2 -> C       UNO D3 -> G       UNO D4 -> F       UNO D5 -> M
  UNO D6 -> U       UNO D7 -> S       UNO D8 -> W       UNO D9 -> R
  UNO D10 <- final gate output, with A removed
  UNO GND -- breadboard GND

Use compatible 5 V logic and a common ground. Disconnect other drivers from
the eight input nodes before connecting UNO outputs. Check the IC pinouts
and power connections. The built-in L LED mirrors D10. No external resistor
is required for the LED. An unconnected D10 can float, so keep it connected.

The game reads all three suspects through the one breadboard in sequence.
The selected suspect is left on the LED. The verdict is calculated in Java
from the three physical results. Closing the game normally clears the inputs.
The sketch continuously mirrors D10; an abrupt shutdown can leave the last
input state on the UNO until reset.

Keep the assets folder beside pom.xml. The game saves progress in data/.
For an offline Java equation check, run cocp.InvestigationGUI with --self-test.
That check does not open the Arduino port.
