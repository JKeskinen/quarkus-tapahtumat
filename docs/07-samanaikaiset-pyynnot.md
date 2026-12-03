# 7. Samanaikaiset pyynnöt

## 7.1 Spring: säie per pyyntö

Kurssin Spring Boot -sovellukset käyttivät Spring MVC:tä ja Tomcatia. Tomcatissa on säiepooli (oletuksena enintään 200 säiettä), ja **jokainen pyyntö saa oman säikeen** koko käsittelyn ajaksi. Jos pyyntö odottaa tietokantaa, sen säie odottaa mukana. Malli on yksinkertainen, koska koodi voi olla tavallista "pysähtyvää" (*blocking*) koodia. Haittana on, että samanaikaisten pyyntöjen määrää rajoittaa säikeiden määrä.

## 7.2 Quarkus: event loop ja worker-säikeet

Quarkusin HTTP-palvelimena on **Vert.x**, joka perustuu *event loop* -malliin:

- **Event loop -säikeitä** on vähän, oletuksena kaksi jokaista suoritinydintä kohden. Ne vastaanottavat kaikki pyynnöt ja hoitavat nopeat, odottamattomat työt.
- Event loop -säiettä **ei saa pysäyttää**. Jos se odottaisi tietokantaa, kaikki muut sen hoitamat pyynnöt odottaisivat mukana.
- Pysähtyvää koodia varten on erillinen **worker-säiepooli** (oletuksena vähintään 200 säiettä, vrt. Tomcat).

Quarkus REST päättelee metodin paluutyypistä, missä säikeessä metodi ajetaan:

| Paluutyyppi | Missä ajetaan | Esimerkki |
|---|---|---|
| Tavallinen olio, lista, `Response` tai `TemplateInstance` | worker-säikeessä (pysähtyvä koodi sallittu) | kaikki tämän projektin metodit |
| `Uni<T>` tai `Multi<T>` (reaktiivinen) | event loopissa (ei saa pysähtyä) | reaktiivinen Hibernate, Mutiny |

Tämän projektin kaikki kontrollerimetodit palauttavat tavallisia olioita ja käyttävät tavallista Hibernate ORM:ää ja `@Transactional`-annotaatiota. Siksi ne ajetaan worker-säikeissä, ja käytännössä malli on **sama kuin Springissä: säie per pyyntö**. Event loop toimii vain vastaanottajana, joka siirtää työn worker-säikeelle.

Event loopin näkee lokista. Kirjautumisevästeen käsittely tapahtuu event loop -säikeessä:

```
WARN [io.quarkus.vertx.http.runtime.security.FormAuthenticationMechanism] (vert.x-eventloop-thread-9) ...
```

Worker-säikeiden nimet ovat muotoa `executor-thread-N`. Kehitystilassa sen näkee esimerkiksi Hibernaten SQL-lokiriveistä, jotka tulostuvat kontrollerimetodin aikana.

## 7.3 Vaihtoehdot

| Tapa | Quarkus | Spring |
|---|---|---|
| Säie per pyyntö (tämä projekti) | oletus tavallisilla paluutyypeillä | Spring MVC + Tomcat |
| Reaktiivinen, ei pysähtyvää koodia | `Uni`/`Multi` + Hibernate Reactive | Spring WebFlux + R2DBC |
| Virtuaalisäikeet (Java 21) | `@RunOnVirtualThread` metodilla | `spring.threads.virtual.enabled=true` (Spring Boot 3.2+) |

**Virtuaalisäikeet** ovat Java 21:n kevyitä säikeitä. Niitä voi olla satoja tuhansia, joten pysähtyvä koodi ei enää rajoita samanaikaisten pyyntöjen määrää. Koodi pysyy tavallisena. Tässä projektissa niitä ei käytetä, koska kuormaa on vähän.

## 7.4 Samanaikaisuus ja tietokanta

Kun pyynnöt ajetaan rinnakkain, kaksi pyyntöä voi muuttaa samaa tietoa yhtä aikaa. Tässä sovelluksessa riski on ilmoittautumisessa: kaksi käyttäjää voisi viedä saman viimeisen paikan. Se on ratkaistu transaktiolla ja tapahtuman rivin lukitsemisella (`PESSIMISTIC_WRITE`), ks. luku 4.6. Ratkaisu on sama kuin Springissä, koska molemmat käyttävät samaa Hibernatea ja samaa tietokannan lukitusta.

## 7.5 Mitä tästä kannattaa muistaa

- Quarkusissa voi kirjoittaa samanlaista pysähtyvää koodia kuin Springissä, kunhan metodi palauttaa tavallisen olion.
- Jos käytät reaktiivisia tyyppejä (`Uni`), et saa kutsua pysähtyvää koodia (esim. tavallista Hibernatea). Quarkus antaa silloin virheen, jossa kerrotaan, että event loop -säie on estetty (*"You have attempted to perform a blocking operation on an IO thread"*).
- Metodin voi siirtää worker-säikeeseen myös annotaatiolla `@Blocking`.

## Lähteitä

- [Quarkus: Quarkus REST, execution model](https://quarkus.io/guides/rest#execution-model-blocking-non-blocking)
- [Quarkus: Reactive architecture](https://quarkus.io/guides/quarkus-reactive-architecture)
- [Quarkus: Virtual thread support](https://quarkus.io/guides/virtual-threads)
