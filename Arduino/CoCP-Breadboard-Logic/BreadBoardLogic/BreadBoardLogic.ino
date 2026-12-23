const byte inputDrivers[] = {2, 3, 4, 5, 6, 7, 8, 9};
const byte circuitOutput = 10;
char command[16];
byte used = 0;
bool driving = false;

void setup() {
  for (byte pin : inputDrivers) {
    digitalWrite(pin, LOW);
    pinMode(pin, OUTPUT);
  }
  driving = true;
  pinMode(circuitOutput, INPUT);
  pinMode(LED_BUILTIN, OUTPUT);
  digitalWrite(LED_BUILTIN, LOW);
  Serial.begin(9600);
}

void readRequest() {
  command[used] = 0;
  bool valid = used == 12 && command[0] == 'S' &&
               command[1] == 'E' && command[2] == 'T' && command[3] == ' ';
  for (byte i = 4; i < used; i++)
    if (command[i] != '0' && command[i] != '1') valid = false;
  if (!valid) return;

  for (byte i = 0; i < 8; i++) {
    digitalWrite(inputDrivers[i], command[4 + i] == '1' ? HIGH : LOW);
    if (!driving) pinMode(inputDrivers[i], OUTPUT);
  }
  driving = true;
  delay(2); // Allow the physical gates to settle.
  bool result = digitalRead(circuitOutput) == HIGH;
  digitalWrite(LED_BUILTIN, result ? HIGH : LOW);
  Serial.print("RESULT ");
  Serial.println(result ? 1 : 0);
}

void loop() {
  // Follow the physical output continuously, even between game requests.
  digitalWrite(LED_BUILTIN, digitalRead(circuitOutput) == HIGH ? HIGH : LOW);
  while (Serial.available()) {
    char ch = Serial.read();
    if (ch == '\r') continue;
    if (ch == '\n') {
      readRequest();
      used = 0;
    } else if (used < sizeof(command) - 1) {
      command[used++] = ch;
    } else {
      used = 0;
    }
  }
}
