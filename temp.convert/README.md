# Temperature Converter (Java + HTML + CSS + JavaScript)

A simple, attractive full-stack temperature converter built using **only Java (JDK standard library), HTML, CSS, and JavaScript** — zero external libraries or frameworks.

## Project Files
- `src/TemperatureConverter.java` — Core conversion engine (Celsius, Fahrenheit, Kelvin) + optional CLI prompt
- `src/TemperatureServer.java` — Pure Java HTTP server (`com.sun.net.httpserver.HttpServer`) serving the frontend and `/api/convert` + `/api/history` endpoints
- `src/TemperatureConverterTest.java` — Java unit tests
- `public/index.html`, `public/styles.css`, `public/app.js` — Simple, responsive web interface

## Compile & Run

```powershell
javac -d out src/*.java
java -cp out TemperatureServer
```

Then open `http://localhost:8080` in your browser.

### Run Java Unit Tests

```powershell
java -ea -cp out TemperatureConverterTest
```

### Run Interactive Terminal CLI

```powershell
java -cp out TemperatureConverter
```
