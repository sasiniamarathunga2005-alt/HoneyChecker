#include <NimBLEDevice.h>
#include <Wire.h>
#include <OneWire.h>
#include <DallasTemperature.h>
#include "Adafruit_TCS34725.h"

// --- BLE Configuration (Matches Constants.java in App) ---
#define DEVICE_NAME  "HoneyCheck"
#define SERVICE_UUID "4fafc201-1fb5-459e-8fcc-c5c9c331914b"
#define CHAR_UUID    "beb5483e-36e1-4688-b7f5-ea07361b26a8"

NimBLEServer* pServer = NULL;
NimBLECharacteristic* pCharacteristic = NULL;
bool deviceConnected = false;
bool oldDeviceConnected = false;

// --- Pin Definitions (ESP32-C3 Super Mini) ---
#define MOISTURE_PIN 0
#define TDS_PIN      1
#define PH_PIN       2
#define ONE_WIRE_BUS 4
#define SDA_PIN      8
#define SCL_PIN      9

// --- 1. Calibrated Soil Moisture Values ---
const int DRY_VALUE = 3900;
const int WET_VALUE = 2000;

// --- 2. Your Calibrated pH Sensor Values ---
const float V_pH7 = 3.09;     // Voltage obtained in pH 6.86 solution
const float slope = 0.1315;   // (3.48V - 2.80V) / (9.18 - 4.01)

// --- 3. Your Calibrated TDS Sensor Value ---
const float kValue = 1.1;    

// --- Objects ---
OneWire oneWire(ONE_WIRE_BUS);
DallasTemperature tempSensor(&oneWire);
Adafruit_TCS34725 tcs = Adafruit_TCS34725(TCS34725_INTEGRATIONTIME_50MS, TCS34725_GAIN_4X);

// --- BLE Connection Callbacks ---
class MyServerCallbacks: public NimBLEServerCallbacks {
    void onConnect(NimBLEServer* pServer, NimBLEConnInfo& connInfo) override {
      deviceConnected = true;
      Serial.println(">> HoneyChecker App Connected!");
    }

    void onDisconnect(NimBLEServer* pServer, NimBLEConnInfo& connInfo, int reason) override {
      deviceConnected = false;
      Serial.println(">> HoneyChecker App Disconnected!");
    }
};

void setup() {
  Serial.begin(115200);
  delay(1000);

  tempSensor.begin();
  Wire.begin(SDA_PIN, SCL_PIN);

  if (tcs.begin()) {
    Serial.println("TCS34725 Color Sensor Found!");
  } else {
    Serial.println("Warning: No TCS34725 found ... check wiring");
  }

  // Initialize NimBLE
  NimBLEDevice::init(DEVICE_NAME);
  NimBLEDevice::setMTU(185);

  pServer = NimBLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());

  NimBLEService *pService = pServer->createService(SERVICE_UUID);
  pCharacteristic = pService->createCharacteristic(
                      CHAR_UUID,
                      NIMBLE_PROPERTY::READ |
                      NIMBLE_PROPERTY::NOTIFY
                    );

  pService->start();

  // Start BLE Advertising
  NimBLEAdvertising *pAdvertising = NimBLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID);
  pAdvertising->enableScanResponse(true);
  pAdvertising->start();

  Serial.println("=== Smart Honey Quality Detector Ready & Advertising as 'HoneyCheck' ===");
}

void loop() {
  // --- 1. DS18B20 Temperature Sensor ---
  tempSensor.requestTemperatures();
  float tempC = tempSensor.getTempCByIndex(0);
  if (tempC == -127.00 || tempC < -10.0) {
    tempC = 28.0;
  }

  // --- 2. TCS34725 RGB Color Sensor ---
  uint16_t rawR, rawG, rawB, rawC;
  tcs.getRawData(&rawR, &rawG, &rawB, &rawC);
  int r = 0, g = 0, b = 0;
  if (rawC > 0) {
    r = constrain((int)((float)rawR / rawC * 255.0), 0, 255);
    g = constrain((int)((float)rawG / rawC * 255.0), 0, 255);
    b = constrain((int)((float)rawB / rawC * 255.0), 0, 255);
  }

  // --- 3. Capacitive Soil Moisture Sensor ---
  long moistSum = 0;
  for (int i = 0; i < 20; i++) {
    moistSum += analogRead(MOISTURE_PIN);
    delay(10);
  }
  int moistRaw = moistSum / 20;
  float moisturePercent = map(moistRaw, DRY_VALUE, WET_VALUE, 0, 100);
  moisturePercent = constrain(moisturePercent, 0.0, 100.0);

  // --- 4. Analog TDS Sensor (With Calibration kValue) ---
  long tdsSum = 0;
  for (int i = 0; i < 10; i++) {
    tdsSum += analogRead(TDS_PIN);
    delay(20);
  }
  int tdsRaw = tdsSum / 10;
  float tdsVoltage = tdsRaw * (3.3 / 4095.0);
  float compensationCoeff = 1.0 + 0.02 * (tempC - 25.0);
  float compVoltage = tdsVoltage / compensationCoeff;
  float tdsValue = (133.42 * pow(compVoltage, 3) - 255.86 * pow(compVoltage, 2) + 857.39 * compVoltage) * 0.5 * kValue;
  if (tdsValue < 0) tdsValue = 0;

  // --- 5. Analog pH Sensor ---
  long phSum = 0;
  for (int i = 0; i < 10; i++) {
    phSum += analogRead(PH_PIN);
    delay(10);
  }
  float phRaw = phSum / 10.0;
  float pinVoltage = phRaw * (3.3 / 4095.0);
  float actualVoltage = pinVoltage * 1.5;
  float phValue = 6.86 + ((V_pH7 - actualVoltage) / slope);
  phValue = constrain(phValue, 0.0, 14.0);

  // --- Print All Readings to Serial Monitor ---
  Serial.println("========================================");
  Serial.printf("Temp     : %.2f °C\n", tempC);
  Serial.printf("pH Value : %.2f (Voltage: %.2f V)\n", phValue, actualVoltage);
  Serial.printf("TDS      : %.1f ppm (Raw: %d)\n", tdsValue, tdsRaw);
  Serial.printf("Moisture : %.1f %% (Raw: %d)\n", moisturePercent, moistRaw);
  Serial.printf("Color    : R:%d | G:%d | B:%d (Raw Clear:%d)\n", r, g, b, rawC);

  // --- Send Data to HoneyChecker App via BLE ---
  char jsonPayload[128];
  snprintf(jsonPayload, sizeof(jsonPayload),
           "{\"m\":%.1f,\"ph\":%.2f,\"tds\":%.1f,\"t\":%.1f,\"r\":%d,\"g\":%d,\"b\":%d}",
           moisturePercent, phValue, tdsValue, tempC, r, g, b);

  if (deviceConnected) {
    pCharacteristic->setValue((uint8_t*)jsonPayload, strlen(jsonPayload));
    pCharacteristic->notify();
    Serial.print("Sent to App -> ");
    Serial.println(jsonPayload);
  }

  // --- Handle Reconnection ---
  if (!deviceConnected && oldDeviceConnected) {
    delay(500);
    NimBLEDevice::startAdvertising();
    Serial.println("Restarted BLE Advertising...");
    oldDeviceConnected = deviceConnected;
  }
  if (deviceConnected && !oldDeviceConnected) {
    oldDeviceConnected = deviceConnected;
  }

  delay(1500);
}
