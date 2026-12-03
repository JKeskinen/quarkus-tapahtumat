# 1. Kehitysympäristön pystytys: Java 21 + Quarkus

Tässä luvussa asennetaan kaikki, mitä Quarkus-sovelluksen kehittämiseen tarvitaan, ja luodaan uusi projekti alusta asti. Ohje on kirjoitettu Windows 11:lle, mutta komennot toimivat lähes sellaisenaan macOS:llä ja Linuxilla.

> **Springin osaajalle:** Quarkus on Springin tavoin JVM:llä toimiva sovelluskehys, ja projekti rakennetaan samalla tavalla Mavenilla (tai Gradlella). Suurin ero näkyy heti alussa. Spring Boot tutkii sovelluksen (classpath-skannaus, proxyt, reflektio) **käynnistyksen yhteydessä**, kun taas Quarkus tekee saman työn jo **käännösaikana**. Siksi Quarkus käynnistyy nopeasti ja vie vähän muistia, mikä on hyödyllistä konteissa ja pilvessä.

## 1.1 Mitä asennetaan

| Työkalu | Versio | Mihin tarvitaan | Springissä vastaava |
|---|---|---|---|
| JDK (Eclipse Temurin) | 21 LTS | Kääntäminen ja ajaminen. Quarkus 3 vaatii vähintään Java 17:n | Sama |
| Maven | 3.9+ (tai projektin oma `mvnw`) | Build-työkalu | Sama |
| Docker Desktop | uusin | Dev Services käynnistää PostgreSQL:n automaattisesti, lisäksi image-buildit ja `docker compose` | Spring Boot Docker Compose -tuki / Testcontainers |
| Git | uusin | Versionhallinta, palautus GitHubiin | Sama |
| VS Code + *Extension Pack for Java* + *Quarkus* (Red Hat) | uusin | Editori, Quarkus-laajennus antaa `application.properties`-täydennykset | *Spring Boot Extension Pack* |
| OpenShift CLI `oc` | uusin | Sovelluksen vienti CSC Rahtiin (luku 8) | – |
| Quarkus CLI (valinnainen) | uusin | `quarkus create app`, `quarkus dev` | Spring Boot CLI / start.spring.io |

### Asennus wingetillä (PowerShell, järjestelmänvalvojana)

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
winget install Docker.DockerDesktop
winget install Git.Git
winget install Microsoft.VisualStudioCode
```

**Jos winget ei toimi** (*"The term 'winget' is not recognized"*), asenna ohjelmat selaimesta:

- **JDK 21:** [adoptium.net](https://adoptium.net/temurin/releases/?version=21&os=windows&arch=x64&package=jdk) → `.msi`. Valitse asennuksen Custom Setup -vaiheessa **Set JAVA_HOME variable**, niin asennusohjelma asettaa `JAVA_HOME`:n itse.
- **Docker Desktop:** [docker.com/products/docker-desktop](https://www.docker.com/products/docker-desktop/) → Download for Windows. Jätä "Use WSL 2" valituksi.

Docker Desktop käyttää Windowsissa WSL2:ta. Tarkista komennolla `wsl --status`, että oletusversio on 2.

Mavenia ei tarvitse asentaa erikseen, koska luotuun projektiin tulee mukaan Maven Wrapper (`mvnw` / `mvnw.cmd`).

### Projektikohtainen JDK (suositus, jos koneella on muita Java-projekteja)

Jos muut projektit (esim. kurssin Spring-tehtävät) käyttävät vanhempaa JDK:ta, **älä muuta yleistä `JAVA_HOME`:a**. Lukitse JDK projektikansioon:

- **`.vscode/settings.json`**: `java.jdt.ls.java.home` ja `java.configuration.runtimes` kertovat VS Coden Java-laajennukselle, mitä JDK:ta käytetään. `terminal.integrated.env.windows` asettaa `JAVA_HOME`:n ja `Path`:n vain tämän kansion VS Code -terminaaleihin, ja `maven.terminal.customEnv` tekee saman Maven-laajennukselle.
- **`dev-env.ps1`**: VS Coden ulkopuolisessa PowerShellissä ajetaan `. .\dev-env.ps1`, joka asettaa muuttujat vain kyseiseen ikkunaan.

`.vscode/settings.json` ei ole repossa, koska JDK:n polku on eri jokaisella koneella. Luo tiedosto itse ja vaihda polku oman asennuksesi kansioon (`C:\Program Files\Eclipse Adoptium\` -kansiosta näet versionumeron):

```json
{
  "java.jdt.ls.java.home": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.13.10002-hotspot",
  "jdk.jdkhome": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.13.10002-hotspot",

  "java.configuration.runtimes": [
    {
      "name": "JavaSE-21",
      "path": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.13.10002-hotspot",
      "default": true
    }
  ],

  "maven.terminal.customEnv": [
    {
      "environmentVariable": "JAVA_HOME",
      "value": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.13.10002-hotspot"
    }
  ],

  "terminal.integrated.env.windows": {
    "JAVA_HOME": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.13.10002-hotspot",
    "Path": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.13.10002-hotspot\\bin;C:\\Windows\\System32\\WindowsPowerShell\\v1.0;${env:LOCALAPPDATA}\\Microsoft\\WindowsApps;${env:Path}"
  }
}
```

Huomaa, että Temurin-asennusohjelma lisää oletuksena oman `bin`-kansionsa **järjestelmän** PATHin alkuun ja asettaa järjestelmän `JAVA_HOME`:n. Jos et halua sitä, poista valinnat *Add to PATH* ja *Set JAVA_HOME* asennuksen Custom Setup -vaiheessa.

### JAVA_HOME kuntoon (jos koneella on vain tämä projekti)

Quarkus ja Maven käyttävät sitä JDK:ta, johon `JAVA_HOME` osoittaa. Jos koneella on useampi JDK (esim. vanhemmilta kursseilta), tarkista asetus:

```powershell
echo $env:JAVA_HOME
java -version
```

Jos versio on alle 21, aseta muuttuja pysyvästi (polku asennuksen mukaan):

```powershell
[Environment]::SetEnvironmentVariable("JAVA_HOME", "C:\Program Files\Eclipse Adoptium\jdk-21.x.x-hotspot", "User")
```

Avaa tämän jälkeen terminaali **ja VS Code** uudelleen, jotta muutos tulee voimaan.

### Tarkistus

```powershell
java -version        # openjdk version "21..."
mvn -version         # "Java version: 21..."  (tai .\mvnw -version projektikansiossa)
docker version       # Server-osio näkyy, kun Docker Desktop on käynnissä
git --version
```

## 1.2 Projektin luominen

Springissä projekti luodaan yleensä sivulla [start.spring.io](https://start.spring.io). Quarkusin vastaava sivu on [code.quarkus.io](https://code.quarkus.io), mutta projektin voi luoda myös suoraan Mavenilla ilman erillisiä työkaluja:

```powershell
mvn io.quarkus.platform:quarkus-maven-plugin:3.40.1:create `
  "-DprojectGroupId=fi.projektityo" `
  "-DprojectArtifactId=tapahtumat" `
  "-DjavaVersion=21" `
  "-Dextensions=rest-jackson,hibernate-orm-panache,jdbc-postgresql,flyway,security-jpa,hibernate-validator,smallrye-health"
```

Quarkus 3.40 on LTS-versio (Long Term Support, tuki 12 kk). Kurssityössä kannattaa valita LTS, jotta dokumentaatio ja kirjastot pysyvät yhteensopivina.

Springin "starterit" ovat Quarkusissa **laajennuksia** (extensions):

| Quarkus-laajennus | Mitä tekee | Spring-vastine |
|---|---|---|
| `rest-jackson` | REST-reitit (JAX-RS / Jakarta REST) + JSON | `spring-boot-starter-web` |
| `hibernate-orm-panache` | JPA/Hibernate + Panache-apuluokat | `spring-boot-starter-data-jpa` |
| `jdbc-postgresql` | PostgreSQL-ajuri ja yhteyspooli (Agroal) | `postgresql` + HikariCP |
| `flyway` | Tietokantamigraatiot | `flyway-core` |
| `security-jpa` | Käyttäjät tietokannasta, bcrypt-salasanat | `spring-boot-starter-security` + oma `UserDetailsService` |
| `hibernate-validator` | Bean Validation (`@NotBlank`, `@Valid`) | `spring-boot-starter-validation` |
| `smallrye-health` | `/q/health`-terveystarkistus (Rahti/Kubernetes käyttää) | `spring-boot-starter-actuator` |

Laajennuksia voi lisätä myöhemmin komennolla:

```powershell
.\mvnw quarkus:add-extension "-Dextensions=nimi"
```

## 1.3 Kehitystila (dev mode)

```powershell
.\mvnw quarkus:dev
```

Kehitystila on Quarkusin tunnetuimpia ominaisuuksia:

- **Live reload**: koodimuutos tulee voimaan seuraavassa HTTP-pyynnössä ilman uudelleenkäynnistystä (vrt. Spring DevTools, joka käynnistää sovelluksen uudelleen).
- **Dev Services**: jos `application.properties`-tiedostossa ei ole tietokannan osoitetta, Quarkus käynnistää PostgreSQL-kontin automaattisesti Dockerilla. Siksi Docker Desktopin pitää olla käynnissä.
- **Dev UI** löytyy osoitteesta http://localhost:8080/q/dev-ui. Sieltä näkee laajennukset, konfiguraation, tietokannan ja testit.
- Painamalla terminaalissa `r` testit ajetaan jatkuvasti taustalla.

## 1.4 Ajoympäristö: CSC Rahti

Sovellus ajetaan lopuksi CSC:n **Rahti**-palvelussa, joka on OpenShift/Kubernetes-pohjainen konttialusta. Se on maksuton opetuskäytössä. Valmistelut:

1. Kirjaudu osoitteessa [my.csc.fi](https://my.csc.fi) Haka-tunnuksilla.
2. Luo projekti (*Projects → New project*, tyyppi opiskelija/kurssi):
   - **End date**: korkeintaan 6 kk eteenpäin.
   - **Comments**: kurssin koodi ja nimi.
   - **Services**-välilehdellä valitse **Rahti**.
   - Huomaa ehto: *"Student projects are not allowed to process personal data."* Sovelluksessa käytetään vain keksittyjä testikäyttäjiä.
3. Kun projekti on hyväksytty, sen numero (esim. `project_2001234`) näkyy projektin tiedoissa. Sitä tarvitaan Rahti-projektia luotaessa.
4. Asenna `oc`-komentorivityökalu Rahti-konsolin ohjeesta (*?* → *Command line tools*).

Varsinainen vienti Rahtiin käsitellään luvussa 8.

## 1.5 Karikot

- **Vanha JAVA_HOME.** Koneella oli aiemmilta kursseilta JDK 11 ja `JAVA_HOME` osoitti siihen. Maven käytti sitä, vaikka uudempikin JDK oli asennettu, joten Quarkus 3 ei kääntynyt. Tarkista aina `mvn -version`, koska se kertoo, mitä JDK:ta Maven oikeasti käyttää.
- **Tyhjä JDK-kansio.** `C:\Program Files\Java\jdk-21` oli olemassa mutta tyhjä (keskeytynyt tai poistettu asennus). Maven ilmoitti vain *"The JAVA_HOME environment variable is not defined correctly"*. Tarkista, että `%JAVA_HOME%\bin\java.exe` on olemassa.
- **Winget puuttui.** Komento ei ollut käytettävissä edes järjestelmänvalvojan PowerShellissä (App Installer rikki tai puuttuu). Asennuspaketit ladattiin suoraan valmistajien sivuilta.
- **`mvnw.cmd`: "'powershell' is not recognized".** Maven Wrapper kutsuu Windows PowerShelliä (`powershell.exe`), jonka kansio `C:\Windows\System32\WindowsPowerShell\v1.0` puuttui PATHista. Korjattiin lisäämällä se projektikohtaiseen PATHiin (`.vscode/settings.json` ja `dev-env.ps1`).
- **Staattinen sivu ei näy (404 / ohjaus Dev UI:hin).** HTML-tiedostot kuuluvat kansioon `src/main/resources/META-INF/resources/` (Springissä `static/`). Jos kansio luodaan vasta, kun `quarkus:dev` on jo käynnissä, Quarkus ei huomaa sitä. Sovellus pitää käynnistää kerran uudelleen, ja sen jälkeen live reload toimii.
- **Docker ei käynnissä.** Jos Docker Desktop ei ole käynnissä, `quarkus:dev` kaatuu Dev Servicesin virheeseen. Käynnistä Docker Desktop ensin.
- **PowerShell ja Maven-parametrit.** PowerShellissä `-D`-parametrit on laitettava lainausmerkkeihin (`"-Dextensions=..."`), muuten pisteet ja pilkut tulkitaan väärin.

## Lähteitä

- [Quarkus: Getting started](https://quarkus.io/guides/getting-started)
- [Quarkus: Dev Services](https://quarkus.io/guides/dev-services)
- [Quarkus releases / LTS](https://quarkus.io/releases)
- [CSC Rahti -dokumentaatio](https://docs.csc.fi/cloud/rahti/)
