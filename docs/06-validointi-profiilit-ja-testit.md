# 6. Syötteiden tarkistus, asetusprofiilit ja testit

## 6.1 Syötteiden tarkistus

Tarkistukset tehdään samoilla **Bean Validation** -annotaatioilla kuin Springissä (`@NotBlank`, `@Size`, `@Future` ...). Laajennus on `quarkus-hibernate-validator`, ja Springissä vastaava on `spring-boot-starter-validation`.

Uuden tapahtuman runko on record, jonka kentissä on tarkistukset ja suomenkieliset virheilmoitukset:

```java
public record UusiTapahtuma(
    @NotBlank(message = "Otsikko puuttuu")
    @Size(max = 100, message = "Otsikko saa olla enintään 100 merkkiä")
    String otsikko,

    @Size(max = 2000, message = "Kuvaus saa olla enintään 2000 merkkiä")
    String kuvaus,

    @NotNull(message = "Alkamisaika puuttuu")
    @Future(message = "Alkamisajan pitää olla tulevaisuudessa")
    LocalDateTime alkamisaika,

    @Positive(message = "Osallistujia pitää olla vähintään yksi")
    int enimmaisOsallistujat,

    @NotNull(message = "Tapahtumapaikka puuttuu")
    Long tapahtumapaikkaId
) {}
```

Kontrollerissa riittää `@Valid`:

```java
@POST
@Authenticated
@Consumes(MediaType.APPLICATION_JSON)
public Response luo(@Valid UusiTapahtuma uusi) { ... }
```

Jos syöte on virheellinen, metodia ei kutsuta ollenkaan. Quarkus palauttaa vastauksen 400 ja JSON-kuvauksen jokaisesta virheellisestä kentästä:

```json
{
  "title": "Constraint Violation",
  "status": 400,
  "violations": [
    {"field": "luo.uusi.alkamisaika", "message": "Alkamisajan pitää olla tulevaisuudessa"},
    {"field": "luo.uusi.otsikko", "message": "Otsikko puuttuu"},
    {"field": "luo.uusi.enimmaisOsallistujat", "message": "Osallistujia pitää olla vähintään yksi"}
  ]
}
```

| Spring | Quarkus |
|---|---|
| `@Valid @RequestBody Uusi uusi` | `@Valid Uusi uusi` |
| Virhe: `MethodArgumentNotValidException`. Selkeän JSON-vastauksen saa yleensä tekemällä oman `@ControllerAdvice`-luokan. | Valmis JSON-vastaus (`violations`-lista) ilman omaa koodia |
| `BindingResult` lomakkeen virheille | Lomakkeille ei suoraa vastinetta. Virheet käsitellään itse. |

Kaikkia tarkistuksia ei voi tehdä annotaatioilla. Esimerkiksi se, onko tapahtumapaikka olemassa, selviää vasta tietokannasta. Palvelu heittää silloin `IllegalArgumentException`in, ja kontrolleri muuttaa sen vastaukseksi 400 ja `{"virhe": "Tapahtumapaikkaa ei löydy"}`.

## 6.2 Asetusprofiilit

Springissä eri ympäristöjen asetukset ovat omissa tiedostoissaan (`application-dev.properties`, `application-prod.properties`), ja profiili valitaan asetuksella `spring.profiles.active`. Quarkusissa kaikki ovat **samassa tiedostossa**, ja profiili merkitään rivin alkuun:

```properties
# Kaikille profiileille
quarkus.datasource.db-kind=postgresql

# Vain kehitystilassa
%dev.quarkus.hibernate-orm.log.sql=true

# Vain tuotannossa: arvot ympäristömuuttujista
%prod.quarkus.datasource.jdbc.url=${DB_URL}
%prod.quarkus.datasource.username=${DB_USER}
%prod.quarkus.datasource.password=${DB_PASSWORD}
```

Profiili valitaan automaattisesti sen mukaan, miten sovellus käynnistetään:

| Käynnistys | Profiili |
|---|---|
| `.\mvnw quarkus:dev` | `dev` |
| `.\mvnw test` | `test` |
| `java -jar` tai Docker-kontti | `prod` |

### Tietokanta eri profiileissa

- **dev ja test:** tietokannan osoitetta ei ole annettu. Silloin Quarkusin **Dev Services** käynnistää PostgreSQL-kontin automaattisesti Dockerilla ja yhdistää siihen. Testit saavat oman, tyhjän tietokannan.
- **prod:** osoite, käyttäjä ja salasana luetaan ympäristömuuttujista `DB_URL`, `DB_USER` ja `DB_PASSWORD`. Docker Composessa ne annetaan tiedostossa `docker-compose.yml` (luku 8).

Salasanat eivät siis ole koodissa eivätkä `application.properties`-tiedostossa. Merkintä `${DB_PASSWORD}` toimii kuten Springin `${...}`. Jos muuttujaa ei ole asetettu, sovellus ei käynnisty.

## 6.3 Automaattiset testit

Testit ovat tiedostossa `src/test/java/fi/projektityo/tapahtumat/TapahtumatTest.java` ja ajetaan yhdellä komennolla:

```powershell
.\mvnw test
```

Docker Desktopin pitää olla käynnissä, koska testit saavat tietokantansa Dev Servicesiltä.

```java
@QuarkusTest
class TapahtumatTest {

    @Inject
    KayttajaRepository kayttajaRepository;

    @Test
    @Transactional
    void salasanaOnTallennettuTiivisteena() {
        Kayttaja matti = kayttajaRepository.haeTunnuksella("matti");
        assertTrue(BcryptUtil.matches("matti123", matti.salasananTiiviste));
    }
}
```

| Spring | Quarkus |
|---|---|
| `@SpringBootTest` | `@QuarkusTest` |
| `@Autowired` testiluokassa | `@Inject` |
| Testcontainers tai H2-muistikanta | Dev Services (PostgreSQL-kontti automaattisesti) |
| `@WithMockUser` | `@TestSecurity(user = "matti", roles = "KAYTTAJA")` |
| `MockMvc` | REST Assured (`given().when().get("/api/tapahtumat").then().statusCode(200)`) |

`@QuarkusTest` käynnistää koko sovelluksen kerran, ja kaikki testiluokat käyttävät samaa käynnissä olevaa sovellusta. Flyway luo testikantaan taulut ja testidatan samoista migraatioista kuin muissakin profiileissa, joten testit näkevät saman datan kuin kehitystilassa.

Testit tarkistavat:

- testidatan latautumisen
- salasanan tallentamisen tiivisteenä
- `join fetch` -haun ja järjestyksen
- ilmoittautumisten laskemisen

REST-rajapintaa ei ole testattu automaattisesti. Sitä kokeillaan skriptillä `esimerkit.sh`. Testiriippuvuudet `rest-assured` ja `quarkus-test-security` ovat valmiina `pom.xml`:ssä, joten rajapintatestit voi lisätä taulukon mallien mukaan.

## Lähteitä

- [Quarkus: Validation with Hibernate Validator](https://quarkus.io/guides/validation)
- [Quarkus: Configuration reference (profiilit)](https://quarkus.io/guides/config-reference)
- [Quarkus: Testing your application](https://quarkus.io/guides/getting-started-testing)
- [Quarkus: Dev Services](https://quarkus.io/guides/dev-services)
