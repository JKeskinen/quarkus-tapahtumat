# 8. Docker ja Docker Compose

Sovellus ja tietokanta ajetaan konteissa, jotta sovelluksen voi käynnistää millä tahansa koneella, jossa on Docker. Tätä varten projektissa on kaksi tiedostoa:

| Tiedosto | Mitä tekee |
|---|---|
| [src/main/docker/Dockerfile.jvm](../src/main/docker/Dockerfile.jvm) | Ohje sovelluskontin rakentamiseen |
| [docker-compose.yml](../docker-compose.yml) | Käynnistää sovelluksen ja PostgreSQL:n yhdessä |

## 8.1 Käynnistys

```powershell
.\mvnw package -DskipTests
docker compose up --build
```

1. `mvnw package` kääntää sovelluksen kansioon `target/quarkus-app`. Testit ohitetaan (`-DskipTests`), koska ne ajetaan erikseen komennolla `.\mvnw test`.
2. `docker compose up --build` rakentaa sovelluskontin ja käynnistää sen ja tietokannan.

Sovellus on käynnissä, kun lokissa näkyy:

```
tapahtumat 1.0.0-SNAPSHOT on JVM (powered by Quarkus 3.40.1.2) started in 2.248s. Listening on: http://0.0.0.0:8080
Profile prod activated.
```

Pysäytys: `Ctrl+C`. `docker compose down` poistaa kontit, ja koska tietokannalle ei ole määritelty pysyvää tallennustilaa (volume), myös tietokanta tyhjenee. Seuraava käynnistys alkaa siis Flywayn testidatasta.

## 8.2 Dockerfile

Quarkus luo projektin mukana valmiin Dockerfilen. Tiivistettynä se tekee tämän:

```dockerfile
FROM registry.access.redhat.com/ubi10/openjdk-21-runtime:1.24
COPY --chown=185 target/quarkus-app/lib/ /deployments/lib/
COPY --chown=185 target/quarkus-app/*.jar /deployments/
COPY --chown=185 target/quarkus-app/app/ /deployments/app/
COPY --chown=185 target/quarkus-app/quarkus/ /deployments/quarkus/
EXPOSE 8080
USER 185
ENV JAVA_APP_JAR="/deployments/quarkus-run.jar"
ENTRYPOINT [ "/opt/jboss/container/java/run/run-java.sh" ]
```

- Pohjana on Red Hatin Java 21 -ajoympäristö. Kontissa ei ole kääntäjää eikä Mavenia, vain se, mitä ajamiseen tarvitaan.
- Sovellus kopioidaan valmiiksi käännettynä kansiosta `target/quarkus-app`. Siksi `mvnw package` pitää ajaa ennen kontin rakentamista.
- Sovellus ajetaan tavallisena käyttäjänä (185) eikä pääkäyttäjänä. Tämä on vaatimus esimerkiksi CSC Rahdissa (OpenShift).

**Ero Springiin:** Spring Boot paketoi sovelluksen yhdeksi "fat jariksi", jossa ovat kaikki kirjastot. Quarkus tekee oletuksena kansion `quarkus-app`, jossa kirjastot (`lib/`) ovat erillään sovelluksen omasta koodista (`app/`). Kontin kerroksissa tämä tarkoittaa, että kun vain oma koodi muuttuu, kirjastokerrosta ei tarvitse rakentaa uudelleen.

`.dockerignore` päästää kontin rakennukseen vain kansion `target/quarkus-app` sisällön, joten lähdekoodi ja muut tiedostot eivät päädy konttiin.

## 8.3 docker-compose.yml

```yaml
services:
  tietokanta:
    image: postgres:17
    environment:
      POSTGRES_DB: tapahtumat
      POSTGRES_USER: tapahtumat
      POSTGRES_PASSWORD: tapahtumat-salasana
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U tapahtumat -d tapahtumat"]
      interval: 2s
      retries: 20

  sovellus:
    build:
      context: .
      dockerfile: src/main/docker/Dockerfile.jvm
    ports:
      - "8080:8080"
    environment:
      DB_URL: jdbc:postgresql://tietokanta:5432/tapahtumat
      DB_USER: tapahtumat
      DB_PASSWORD: tapahtumat-salasana
      SESSION_KEY: paikallisen-demon-salausavain
    depends_on:
      tietokanta:
        condition: service_healthy
```

- **Palvelun nimi on osoite.** Sovellus löytää tietokannan osoitteesta `tietokanta:5432`, koska Compose luo konteille yhteisen verkon, jossa palvelun nimi toimii konenimenä. `localhost` viittaisi sovelluskontin sisällä kontin itseensä.
- **Ympäristömuuttujat** `DB_URL`, `DB_USER` ja `DB_PASSWORD` luetaan `application.properties`-tiedoston `%prod`-riveillä (luku 6.2). `SESSION_KEY` on kirjautumisevästeen salausavain (luku 5.3). Sen ansiosta kirjautuminen säilyy, vaikka sovelluskontti käynnistettäisiin uudelleen.
- **`healthcheck` ja `depends_on`.** Sovellus käynnistetään vasta, kun PostgreSQL ottaa yhteyksiä vastaan. Ilman tätä Flyway yrittäisi ajaa migraatioita tietokantaan, joka ei ole vielä valmis, ja käynnistys kaatuisi.
- **Salasanat** ovat tiedostossa selväkielisinä, koska ne ovat paikallisen demon arvoja. Oikeassa tuotannossa ne annettaisiin salaisuuksina (esim. Rahdin Secret).

## 8.4 Kehitystila vs. Docker Compose

| | `.\mvnw quarkus:dev` | `docker compose up` |
|---|---|---|
| Profiili | `dev` | `prod` |
| Tietokanta | Dev Services käynnistää sen automaattisesti | `docker-compose.yml`:n `tietokanta`-palvelu |
| Koodimuutokset | Näkyvät heti (live reload) | Vaativat uuden `mvnw package` ja `--build` |
| SQL-loki | Päällä | Pois |
| Käyttö | Kehitys | Sovelluksen ajaminen kuten tuotannossa, demo |

## 8.5 CSC Rahti

Vientiä CSC Rahtiin ei ole vielä tehty. Rahdin valmistelut on kuvattu luvussa 1.4. Sama kontti toimii Rahdissa, koska sen pohjakuva ja tavallinen käyttäjä (185) sopivat OpenShiftille. Rahdissa tietokannan tunnukset ja kirjautumisevästeen salausavain (`SESSION_KEY`, luku 5.3) annetaan Secret-objekteina, jotka luodaan komentoriviltä eivätkä siksi ole repossa:

```powershell
oc create secret generic tietokanta --from-literal=POSTGRESQL_USER=tapahtumat --from-literal=POSTGRESQL_PASSWORD=<salasana> --from-literal=POSTGRESQL_DATABASE=tapahtumat
oc create secret generic sovellus --from-literal=SESSION_KEY=<vähintään 16 satunnaista merkkiä>
```

## Lähteitä

- [Quarkus: Building a container image / Dockerfile](https://quarkus.io/guides/container-image)
- [Docker: Compose file reference](https://docs.docker.com/reference/compose-file/)
- [CSC Rahti -dokumentaatio](https://docs.csc.fi/cloud/rahti/)
