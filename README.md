# Tapahtumat – Palvelinohjelmoinnin projektityö 2026

Esimerkkisovellus ja oppimateriaali siitä, miten kurssilla Springillä opitut asiat tehdään **Quarkusilla**. Sovelluksessa käyttäjät voivat selata tapahtumia ja ilmoittautua niihin, ja kirjautuneet käyttäjät voivat järjestää omia tapahtumiaan.

Dokumentaatio on kirjoitettu opiskelijalle, joka osaa Springin mutta ei Quarkusia. Luvut ovat kansiossa [docs/](docs/).

## Suunnitelma

|                              |                                                                                      |
| ---------------------------- | ------------------------------------------------------------------------------------ |
| **Tekijä**                   | Juho Keskinen                                                                        |
| **Ohjelmointikieli**         | Java 21                                                                              |
| **Sovelluskehys**            | Quarkus 3.40 (pitkän tuen versio)                                                    |
| **Tietokantakirjasto (ORM)** | Hibernate ORM ja Panache                                                             |
| **Tietokanta**               | PostgreSQL, rakenne luodaan Flyway-migraatioilla                                     |
| **Kirjautuminen**            | Quarkusin lomakekirjautuminen, käyttäjät tietokannasta, salasanoista bcrypt-tiiviste |
| **Ajoympäristö**             | Docker-kontti, CSC Rahti                                                             |

### Tietomalli

```
Käyttäjä 1 ──< Tapahtuma >── 1 Tapahtumapaikka
Käyttäjä 1 ──< Ilmoittautuminen >── 1 Tapahtuma
```

- **Käyttäjä**: käyttäjätunnus, salasanan tiiviste ja rooli (`KAYTTAJA` tai `YLLAPITAJA`).
- **Tapahtumapaikka**: nimi, osoite ja kapasiteetti eli kuinka monta ihmistä paikkaan mahtuu.
- **Tapahtuma**: otsikko, kuvaus, alkamisaika, osallistujien enimmäismäärä, tapahtumapaikka ja järjestäjä (käyttäjä).
- **Ilmoittautuminen**: kuka käyttäjä on ilmoittautunut mihinkin tapahtumaan ja milloin. Sama käyttäjä voi ilmoittautua samaan tapahtumaan vain kerran.

Ilmoittautuminen on käyttäjän ja tapahtuman moni-moneen-liitos. Se on tehty omana entiteettinään eikä pelkkänä `@ManyToMany`-liitoksena, koska liitokseen tallennetaan myös ilmoittautumisaika.

### Istunnot ja kirjautuminen (suunnitelma)

Kirjautuminen tehdään Quarkusin lomakekirjautumisella. Quarkus **ei** pidä palvelimella istuntoa kuten Springin `HttpSession`, vaan kirjautuneen käyttäjän tiedot tallennetaan **salattuun evästeeseen**. Palvelin salaa evästeen omalla salaisella avaimellaan ja tunnistaa käyttäjän jokaisessa pyynnössä purkamalla evästeen. Uloskirjautuminen poistaa evästeen. Evästeen asetukset (HttpOnly, Secure, SameSite) ja CSRF-suojaus käydään läpi dokumentaation omassa luvussa.

### Valinnaiset aiheet

| Aihe                        | Toteutus                                                                                                                              |
| --------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| Roolit ja oikeudet          | Roolit `KAYTTAJA` ja `YLLAPITAJA`. Käyttäjä voi muokata vain omia tapahtumiaan.                                                       |
| Syötteiden tarkistus        | Virheellinen syöte hylätään, ja palvelin palauttaa HTTP 400 -vastauksen ja JSON-muotoisen virheilmoituksen.                           |
| Asetusprofiilit             | Kehitys-, testi- ja tuotantoasetukset samassa `application.properties`-tiedostossa. Salaisuudet luetaan ympäristömuuttujista.         |
| Automaattiset testit        | `@QuarkusTest`-testit, jotka ajetaan komennolla `.\mvnw test`.                                                                        |
| Tietokantatransaktiot       | Ilmoittautumisessa paikkojen tarkistus ja tallennus tehdään yhtenä transaktiona, ja tapahtuman rivi lukitaan (`SELECT … FOR UPDATE`). |
| Tietokantamigraatiot        | Flyway luo taulut. Hibernate vain tarkistaa, että ne vastaavat entiteettejä (vrt. Springin `ddl-auto`).                               |
| Pilvipalvelu                | Sovellus ajetaan CSC Rahdissa.                                                                                                        |
| Palvelimella tuotetut sivut | Qute-sivupohjat (vrt. Thymeleaf), yhteinen pohja kaikille sivuille, tyylit Bootstrapilla.                                             |

## Toteutuksen tila

| Osa                                      | Tila                                                                                          |
| ---------------------------------------- | --------------------------------------------------------------------------------------------- |
| Projektin pohja ja kehitysympäristö      | ✅ valmis ([docs/01-kehitysymparisto.md](docs/01-kehitysymparisto.md))                        |
| Entiteetit ja liitokset                  | ✅ valmis                                                                                     |
| Flyway-migraatiot ja testidata           | ✅ valmis                                                                                     |
| Repositoriot (JOIN FETCH, rivilukko)     | ✅ valmis ja testattu                                                                         |
| HTML-sivujen pohja (Qute + Bootstrap)    | ✅ pohja valmis, tapahtumalista toimii ([docs/02-sivut-qutella.md](docs/02-sivut-qutella.md)) |
| Lomakkeiden käsittely, ilmoittautuminen  | ✅ valmis                                                                                     |
| Palvelukerros ja REST-rajapinta          | ✅ valmis ([esimerkit.sh](esimerkit.sh))                                                      |
| Kirjautuminen ja roolit                  | ✅ valmis                                                                                     |
| Syötteiden tarkistus ja virheilmoitukset | ✅ valmis                                                                                     |
| Docker-kontti ja docker-compose.yml      | ✅ valmis                                                                                     |
| Vienti CSC Rahtiin                       | ⏳ työn alla                                                                                  |

## Käynnistäminen

### Vaatimukset

- JDK 21 (ks. [docs/01-kehitysymparisto.md](docs/01-kehitysymparisto.md), jos koneella on myös vanhempi JDK)
- Docker Desktop käynnissä

Mavenia ei tarvitse asentaa, koska projektissa on mukana Maven Wrapper (`mvnw`).

### Nopea käynnistys uudella koneella (esim. koulun kone)

Komennot ajetaan PowerShellissä.

**1. Tarkista, mitä koneella on:**

```powershell
java -version      # pitää olla 21 tai uudempi
docker version     # Server-osio näkyy, kun Docker Desktop on käynnissä
git --version
```

**2. Hae koodi** (tai GitHubista *Code → Download ZIP* ja pura):

```powershell
git clone https://github.com/JKeskinen/quarkus-tapahtumat.git
cd quarkus-tapahtumat
```

**3. Jos Java on vanhempi kuin 21 eikä koneelle saa asentaa ohjelmia**, käytä JDK:ta ilman asennusta:

1. Lataa [adoptium.net](https://adoptium.net/temurin/releases/?version=21&os=windows&arch=x64&package=jdk)-sivulta JDK 21 **.zip**-pakettina (ei .msi).
2. Pura se kansioon `jdk21` kotihakemistoosi (`C:\Users\<tunnus>\jdk21`).
3. Ota se käyttöön tässä PowerShell-ikkunassa:

```powershell
$env:JAVA_HOME = (Get-ChildItem "$HOME\jdk21" -Directory)[0].FullName
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
```

Asetus on voimassa vain tässä ikkunassa, joten koneen muut ohjelmat eivät muutu. Älä käytä tiedostoa `dev-env.ps1`, koska sen JDK-polku on tekijän koneelta.

**4. Käynnistä Docker Desktop** ja odota, että siinä lukee *Engine running*.

**5. Käynnistä sovellus:**

```powershell
.\mvnw quarkus:dev
```

Ensimmäinen käynnistys lataa Mavenin ja kirjastot, mikä kestää muutaman minuutin. Sovellus on valmis, kun näkyy `Listening on: http://localhost:8080`. Avaa http://localhost:8080 ja kirjaudu tunnuksella `matti` / `matti123`. Sammutus: `q` tai `Ctrl+C`.

**Jos Dockeria ei saa käyntiin**, sovellus ei käynnisty, koska se tarvitsee PostgreSQL-tietokannan. Silloin käytä CSC Rahdissa ajettavaa versiota.

### Docker Compose (sovellus ja tietokanta konteissa)

Näin sovellus ajetaan samalla tavalla kuin tuotannossa. [docker-compose.yml](docker-compose.yml) käynnistää PostgreSQL-tietokannan ja sovelluksen omiin kontteihinsa, ja sovellus lukee tietokannan osoitteen ja tunnukset ympäristömuuttujista.

```powershell
.\mvnw package -DskipTests
docker compose up --build
```

Ensimmäinen komento kääntää sovelluksen kansioon `target/quarkus-app`. Toinen rakentaa siitä kontin tiedoston [src/main/docker/Dockerfile.jvm](src/main/docker/Dockerfile.jvm) mukaan ja käynnistää sen.

- Sovellus: http://localhost:8080
- JSON-rajapinta: http://localhost:8080/api/tapahtumat
- Pysäytys: `Ctrl+C` tai `docker compose down`. `down` poistaa myös tietokannan, joten seuraava käynnistys alkaa testidatasta.

### Kehitystila

Kehitystilassa Quarkus käynnistää PostgreSQL-tietokannan konttiin automaattisesti (Dev Services), ja koodimuutokset näkyvät heti ilman uudelleenkäynnistystä.

```powershell
.\mvnw quarkus:dev
```

- Sovellus: http://localhost:8080
- Quarkusin kehitystyökalut: http://localhost:8080/q/dev-ui
- Terveystarkistus: http://localhost:8080/q/health

Käynnistyksessä Flyway luo taulut ja lisää testidatan.

### Testit

```powershell
.\mvnw test
```

Testit saavat oman, tyhjän tietokannan, joten Dockerin pitää olla käynnissä.

## Testikäyttäjät

Käyttäjät ovat keksittyjä, ja ne luodaan migraatiossa [V2\_\_testidata.sql](src/main/resources/db/migration/V2__testidata.sql). Salasanoista on tallennettu vain bcrypt-tiiviste.

| Käyttäjätunnus | Salasana        | Rooli      |
| -------------- | --------------- | ---------- |
| `yllapitaja`   | `yllapitaja123` | YLLAPITAJA |
| `matti`        | `matti123`      | KAYTTAJA   |
| `maija`        | `maija123`      | KAYTTAJA   |

Testidatassa on lisäksi kolme tapahtumapaikkaa, neljä tapahtumaa ja kolme ilmoittautumista. Tapahtumassa _Pienryhmäsparraus_ on vain kaksi paikkaa, joten sillä voi kokeilla, mitä tapahtuu, kun tapahtuma on täynnä.

## Esimerkkipyynnöt

Kaikki alla olevat pyynnöt voi ajaa kerralla skriptillä [esimerkit.sh](esimerkit.sh). Se tulostaa jokaisen pyynnön kohdalla odotetun ja saadun HTTP-tilakoodin:

```bash
bash esimerkit.sh
```

Skripti olettaa puhtaan tietokannan. Jos ajat sen uudestaan, käynnistä tietokanta ensin alusta: `docker compose down` ja `docker compose up`.

Pyynnöt yksitellen:

Komennot on kirjoitettu Git Bashille (tai Linux/macOS-päätteelle). Sovelluksen pitää olla käynnissä (`docker compose up`).
Kirjautuminen tallentaa salatun evästeen `quarkus-credential` tiedostoon `evasteet.txt`, ja seuraavat pyynnöt lähettävät sen mukana (`-b`).

```bash
# 1. Kaikki tapahtumat JSONina (ei vaadi kirjautumista)
curl http://localhost:8080/api/tapahtumat

# 2. Kirjautuminen matin tunnuksilla -> 302 ja Set-Cookie: quarkus-credential=...
curl -i -c evasteet.txt -d "j_username=matti&j_password=matti123" \
  http://localhost:8080/j_security_check

# 3. Suojattu pyyntö: ilmoittautuminen Kevätjuhlaan (id 3) -> 201
curl -i -b evasteet.txt -X POST http://localhost:8080/api/tapahtumat/3/ilmoittautumiset

# 4. Sama uudestaan -> 409 {"virhe":"Olet jo ilmoittautunut"}
curl -i -b evasteet.txt -X POST http://localhost:8080/api/tapahtumat/3/ilmoittautumiset

# 5. Uusi tapahtuma -> 201 ja luotu tapahtuma JSONina
curl -i -b evasteet.txt -H "Content-Type: application/json" \
  -d '{"otsikko":"Quarkus-ilta","kuvaus":"Demo","alkamisaika":"2027-03-15T18:00:00","enimmaisOsallistujat":10,"tapahtumapaikkaId":1}' \
  http://localhost:8080/api/tapahtumat

# 6. Virheellinen syöte -> 400 ja JSON-kuvaus virheellisistä kentistä
curl -i -b evasteet.txt -H "Content-Type: application/json" \
  -d '{"otsikko":"","alkamisaika":"2020-01-01T10:00:00","enimmaisOsallistujat":0,"tapahtumapaikkaId":1}' \
  http://localhost:8080/api/tapahtumat

# 7. Toisen käyttäjän (maijan) tapahtuman poisto -> 403
curl -i -b evasteet.txt -X DELETE http://localhost:8080/api/tapahtumat/3

# 8. Uloskirjautuminen -> palvelin poistaa evästeen
curl -i -b evasteet.txt -c evasteet.txt -X POST http://localhost:8080/kirjaudu-ulos

# 9. Suojattu pyyntö uloskirjautumisen jälkeen -> 302 ohjaus kirjautumissivulle
curl -i -b evasteet.txt -X POST http://localhost:8080/api/tapahtumat/3/ilmoittautumiset
```

## Projektin rakenne

Rakenne on sama kuin kurssin harjoituksissa: kaikki luokat ovat yhdessä paketissa.

```
src/main/java/fi/projektityo/tapahtumat/
  Kayttaja, Tapahtuma, Tapahtumapaikka, Ilmoittautuminen   entiteetit
  *Repository      tietokantahaut
  TapahtumaService sovelluslogiikka
  TapahtumaController     HTML-sivut (vrt. Springin @Controller)
  TapahtumaApiController  JSON-rajapinta /api/tapahtumat (vrt. @RestController)
  Templates        lista HTML-sivuista
src/main/resources/
  templates/               HTML-sivut (Qute, vrt. Thymeleaf)
  application.properties   asetukset
  db/migration/            Flyway-migraatiot
src/main/docker/Dockerfile.jvm  kontin rakennusohje
src/test/java/             testit
docs/                      oppimateriaali
docker-compose.yml         sovellus ja PostgreSQL konteissa
esimerkit.sh               esimerkkipyynnöt (curl)
```

## Dokumentaatio

1. [Kehitysympäristön pystytys ja projektin luominen](docs/01-kehitysymparisto.md)
2. [HTML-sivut Qutella](docs/02-sivut-qutella.md)
3. [Reitit ja JSON-rajapinta](docs/03-reitit-ja-rest.md)
4. [Tietokanta, ORM ja liitokset (N+1, migraatiot, transaktiot)](docs/04-tietokanta-ja-orm.md)
5. [Istunnot, kirjautuminen ja roolit (evästeet, CSRF)](docs/05-istunnot-ja-kirjautuminen.md)
6. [Syötteiden tarkistus, asetusprofiilit ja testit](docs/06-validointi-profiilit-ja-testit.md)
7. [Samanaikaiset pyynnöt](docs/07-samanaikaiset-pyynnot.md)
8. [Docker ja Docker Compose](docs/08-docker.md)
9. [Karikot, dokumentaatio ja tekoälyn käyttö](docs/09-karikot-ja-tekoaly.md)


