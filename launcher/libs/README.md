# Eclipse Paho MQTT

`paho-mqtt-1.2.5.jar` is the unmodified Eclipse Paho Java MQTT client 1.2.5.
The build downloads it from Maven Central when missing and verifies the SHA-256
below on every build, including cached copies. The JAR is ignored by Git.
Source/artifacts: https://eclipse.dev/paho/clients/java/
Maven coordinate: `org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5`.
SHA-256: `59914287adac506a28d5e8172eed262a22605f3df4d426b9d92f41dae2448185`.
Project license: Eclipse Public License 2.0 / Eclipse Distribution License 1.0.
Upstream licensing: https://github.com/eclipse-paho/paho.mqtt.java

The build packages classes through D8, plus the library properties and
META-INF/services entries required for ResourceBundle and ServiceLoader.
