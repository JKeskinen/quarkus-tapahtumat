# 9. Karikot, dokumentaatio ja tekoälyn käyttö

## 9.1 Karikot

Kehitysympäristön asennukseen liittyvät karikot (JAVA_HOME, winget, `mvnw.cmd` ja PowerShell) on kuvattu luvussa 1.5. Tässä ovat sovelluksen tekemisessä vastaan tulleet.

**Quarkus ja Spring**

- **Panache ei päättele kyselyä metodin nimestä.** Springissä `findByKayttajatunnus` toimii pelkällä metodin nimellä. Panachessa kysely kirjoitetaan itse: `find("kayttajatunnus", arvo)`.
- **Kentät ovat `public`.** Spring-taustalla tämä näyttää väärältä, mutta Panache-tyylissä se on tarkoituksellista. Quarkus tekee getterit ja setterit käännösaikana.
- **Kontrolleria ei kannata kirjoittaa toisen luokan sisään.** Jakarta REST -resurssi (`@Path`-luokka) tehdään omaksi tiedostokseen. Tavallista (ei-staattista) sisäluokkaa Quarkus ei pysty luomaan ilman ulkoluokan oliota, eikä sen osoitteisiin pääse. Pelkät recordit voi kirjoittaa luokan sisään, koska ne ovat aina staattisia.
- **`@Transactional` tulee paketista `jakarta.transaction`**, ei Springin paketista.
- **Lomakekirjautuminen ohjaa myös JSON-pyynnöt kirjautumissivulle (302)**, vaikka API-asiakas odottaisi vastausta 401 (luku 5.6).
- **CSRF-tokenia ei tule automaattisesti.** Spring Security lisää sen oletuksena, Quarkusin lomakekirjautuminen ei (luku 5.4).

**Tietokanta**

- **Ajettua Flyway-migraatiota ei saa muokata.** Muutos kaataa käynnistyksen tarkistussummavirheeseen. Muutokset tehdään uudella `V3__...sql`-tiedostolla. Kehitystilassa Dev Services luo tietokannan joka kerta uudelleen, joten virhe näkyy vasta, kun tietokanta säilyy käynnistysten välillä.
- **N+1 ei näy pienellä datalla.** Laita kehitystilassa SQL-loki päälle (`%dev.quarkus.hibernate-orm.log.sql=true`) ja katso, montako kyselyä yksi sivu tekee.

**Docker**

- **`docker compose up --build` ei käännä Java-koodia.** Dockerfile kopioi valmiin käännöksen kansiosta `target/quarkus-app`. Jos unohtaa ajaa ensin `.\mvnw package -DskipTests`, konttiin päätyy vanha versio tai rakennus kaatuu, koska kansiota ei ole.
- **`docker compose down` tyhjentää tietokannan**, koska tietokannalle ei ole määritelty volumea. Esimerkkiskripti olettaa puhtaan tietokannan, joten tämä on demossa hyödyllistä. Jos dataa halutaan säilyttää, `docker-compose.yml`:ään lisätään volume.
- **Salausavaimen varoitus.** Ilman asetusta `quarkus.http.auth.session.encryption-key` kirjautumiset katkeavat aina, kun kontti käynnistyy uudelleen (luku 5.3).

**Windows**

- **`curl` PowerShellissä.** Windows PowerShell 5.1:ssä `curl` on alias komennolle `Invoke-WebRequest`, joka ei ymmärrä curlin parametreja. Käytä `curl.exe`-komentoa tai Git Bashia. Esimerkkiskripti `esimerkit.sh` on tehty Git Bashille.
- **Rivinvaihdot.** Windowsin rivinvaihdot (CRLF) rikkovat bash-skriptit (`$'\r': command not found`). VS Coden alapalkista tiedoston voi vaihtaa LF-muotoon.
- **Tallentamaton tiedosto.** VS Codessa muutos ei ole levyllä ennen `Ctrl+S`:ää. Skripti ajoi vanhaa versiota kahdesti, ennen kuin tämä huomattiin.

## 9.2 Hyvää dokumentaatiota

| Aihe | Lähde |
|---|---|
| Kaikki Quarkusin oppaat | [quarkus.io/guides](https://quarkus.io/guides/) |
| Ensimmäinen sovellus | [Getting started](https://quarkus.io/guides/getting-started) |
| REST-reitit | [Quarkus REST](https://quarkus.io/guides/rest) |
| Panache | [Hibernate ORM with Panache](https://quarkus.io/guides/hibernate-orm-panache) |
| Kirjautuminen | [Authentication mechanisms](https://quarkus.io/guides/security-authentication-mechanisms) ja [security-jpa](https://quarkus.io/guides/security-jpa) |
| Kaikki asetukset hakutoiminnolla | [All configuration options](https://quarkus.io/guides/all-config) |
| Spring-osaajalle | [Quarkus for Spring developers -kirja (Red Hat, ilmainen)](https://developers.redhat.com/e-books/quarkus-spring-developers) |

Quarkusin oppaat ovat käytännönläheisiä ja ajan tasalla, ja jokaisen oppaan lopussa on luettelo kaikista laajennuksen asetuksista. Kehitystilan Dev UI (http://localhost:8080/q/dev-ui) näyttää käytössä olevat laajennukset, asetukset ja tietokannan, mikä auttaa paljon selvittelyssä.

## 9.3 Tekoälyn käyttö

Projektissa käytettiin tekoälyavustajaa (Claude, Claude Code -laajennus VS Codessa).

### Mihin tekoälyä käytettiin

- Projektin rakenteen suunnitteluun ja Quarkus-laajennusten valintaan.
- Spring–Quarkus-vastaavuuksien selvittämiseen. Esimerkiksi mikä vastaa annotaatioita `@RestController`, `@EntityGraph` ja `HttpSession`.
- Koodiesimerkkeihin: JSON-kontrolleri, palvelun `luo`- ja `poista`-metodit, `docker-compose.yml` ja curl-esimerkkiskripti.
- Projektin tarkistamiseen projektityön vaatimuslistaa vasten.
- Tämän dokumentaation luonnosteluun. Sisältö tarkistettiin ajamalla sovellus ja esimerkkipyynnöt.

### Missä tekoäly johti harhaan

- **Epäselvä ohje johti väärään rakenteeseen.** Tekoäly neuvoi siirtämään DTO-recordit "kontrollerin sisään" mutta ei sanonut selvästi, että kontrolleri on uusi, erillinen tiedosto. Tuloksena koko JSON-kontrolleri päätyi HTML-kontrollerin sisäluokaksi, mikä ei toimi (ks. karikot).
- **Liian raskas ratkaisu.** Dockeria varten tekoäly ehdotti ensin uutta monivaiheista Dockerfilea, `.dockerignore`-muutoksia ja lisäasetuksia. Quarkusin valmiiksi luoma `Dockerfile.jvm` ja yksi `docker-compose.yml` riittivät.
- **Väite työkalusta, joka ei pitänyt paikkaansa.** Tekoäly ehdotti `.rest`-tiedostoa, jonka pyynnöt voisi "ajaa kaikki kerralla". VS Coden REST Client -laajennus ajaa kuitenkin pyynnöt vain yksitellen, ja kaikkien ajaminen olisi vaatinut toisen laajennuksen. Tilalle tehtiin bash-skripti.
- **Puuttuvat importit.** Annetuista koodinpätkistä jäi välillä import pois (esim. `@NotNull`), tai ohjeesta ei käynyt ilmi, mikä import tarvitaan. Käännösvirheet piti selvittää itse.

### Opittua

- Pyydä tekoälyltä koko tiedosto tai tarkka kohta ("korvaa rivit X–Y"), älä pelkkää pätkää ja "lisää tämä sinne".
- Pyydä vain seuraava askel kerrallaan. Pitkä lista ohjeita kerralla johtaa siihen, että yksi epäselvä kohta pysäyttää kaiken.
- Tarkista väitteet ajamalla koodi. Esimerkkiskripti, joka tulostaa odotetun ja saadun HTTP-tilakoodin, paljasti nopeasti, toimiiko rajapinta.
- Kysy tekoälyltä, mikä on **vähin** tarvittava muutos. Muuten se ehdottaa helposti "parhaita käytäntöjä", joita pieni projekti ei tarvitse.
