# 4. Tietokanta, ORM ja liitokset

Quarkusin ORM on sama **Hibernate ORM** kuin Spring Data JPA:n alla, ja entiteetit kirjoitetaan samoilla `jakarta.persistence`-annotaatioilla. Spring Datan repositoriorajapinnan tilalla on **Panache**, joka tekee tavallisista tietokantahauista lyhyitä.

Tietokanta on PostgreSQL, ja sen taulut luodaan **Flyway-migraatioilla** (luku 4.5).

## 4.1 Tietomalli

```
Käyttäjä 1 ──< Tapahtuma >── 1 Tapahtumapaikka
Käyttäjä 1 ──< Ilmoittautuminen >── 1 Tapahtuma
```

| Entiteetti | Taulu | Liitokset |
|---|---|---|
| `Kayttaja` | `kayttajat` | – |
| `Tapahtumapaikka` | `tapahtumapaikat` | – |
| `Tapahtuma` | `tapahtumat` | `@ManyToOne` paikkaan ja järjestäjään (`Kayttaja`) |
| `Ilmoittautuminen` | `ilmoittautumiset` | `@ManyToOne` käyttäjään ja tapahtumaan |

`Ilmoittautuminen` on käyttäjän ja tapahtuman moni-moneen-liitos. Se on tehty omana entiteettinään eikä `@ManyToMany`-liitoksena, koska liitokseen tallennetaan myös ilmoittautumisaika. Sama käyttäjä voi ilmoittautua samaan tapahtumaan vain kerran, ja sen varmistaa tietokannan `UNIQUE (kayttaja_id, tapahtuma_id)` -rajoite.

## 4.2 Entiteetti

```java
@Entity
@Table(name = "tapahtumat")
public class Tapahtuma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String otsikko;
    public String kuvaus;
    public LocalDateTime alkamisaika;

    @Column(name = "enimmais_osallistujat")
    public int enimmaisOsallistujat;

    @ManyToOne(fetch = FetchType.LAZY)
    public Tapahtumapaikka tapahtumapaikka;

    @ManyToOne(fetch = FetchType.LAZY)
    public Kayttaja jarjestaja;
}
```

Annotaatiot ovat samat kuin Springissä. Ero on siinä, että **kentät ovat `public`, eikä gettereitä ja settereitä kirjoiteta**. Quarkus muuttaa kenttäviittaukset (`tapahtuma.otsikko`) käännösaikana getter- ja setter-kutsuiksi, joten Hibernate toimii normaalisti. Lombokia ei tarvita.

## 4.3 Repositorio: PanacheRepository

Springissä repositorio on rajapinta, jonka Spring toteuttaa itse:

```java
// Spring
public interface TapahtumaRepository extends JpaRepository<Tapahtuma, Long> { }
```

Quarkusissa repositorio on tavallinen luokka, joka toteuttaa `PanacheRepository`-rajapinnan:

```java
// Quarkus
@ApplicationScoped
public class KayttajaRepository implements PanacheRepository<Kayttaja> {

    public Kayttaja haeTunnuksella(String kayttajatunnus) {
        return find("kayttajatunnus", kayttajatunnus).firstResult();
    }
}
```

| Spring Data JPA | Panache |
|---|---|
| `findAll()` | `listAll()` |
| `findById(id)` → `Optional` | `findById(id)` → olio tai `null` (`findByIdOptional` palauttaa `Optional`in) |
| `save(olio)` | `persist(olio)` |
| `delete(olio)` | `delete(olio)` |
| `count()` | `count()` |
| `findByKayttajatunnus(...)` (metodin nimestä päätelty kysely) | `find("kayttajatunnus", arvo)` |
| `@Query("select ...")` | `find("select ...", parametrit)` tai `list("select ...")` |

Suurin ero: **Panache ei päättele kyselyä metodin nimestä.** Kysely kirjoitetaan metodin sisään. Lyhyt muoto `find("kayttajatunnus", arvo)` tarkoittaa samaa kuin `where kayttajatunnus = ?1`, ja pidempi muoto on tavallista HQL:ää. Kyselyt ovat silti ORM:n kyselyitä eivätkä käsin kirjoitettua SQL:ää: ne viittaavat entiteetteihin ja kenttiin, eivät tauluihin.

Panachesta on myös toinen tyyli (*active record*), jossa entiteetti perii `PanacheEntity`-luokan ja haut tehdään suoraan entiteetistä (`Tapahtuma.listAll()`). Tässä projektissa käytetään repositorioita, koska se on lähempänä kurssin Spring-rakennetta.

## 4.4 Liitokset ja N+1-ongelma

Liitokset on merkitty `fetch = FetchType.LAZY`. Silloin Hibernate ei hae tapahtumapaikkaa ja järjestäjää samalla, kun tapahtuma haetaan, vaan vasta kun niitä käytetään.

### Ongelma

Tapahtumalista näyttää jokaisen tapahtuman paikan nimen:

```html
{#for tapahtuma in tapahtumat}
  <td>{tapahtuma.tapahtumapaikka.nimi}</td>
{/for}
```

Jos tapahtumat haetaan tavallisella `listAll()`-metodilla, Hibernate tekee:

- 1 kyselyn tapahtumista
- 1 lisäkyselyn **jokaisen** tapahtuman paikasta
- 1 lisäkyselyn jokaisen tapahtuman järjestäjästä

N tapahtumalla kyselyjä on siis jopa 1 + 2N. Tätä kutsutaan **N+1-ongelmaksi**. Pienellä datalla se ei näy, mutta tuhannella tapahtumalla sivu hidastuu selvästi. Ongelman näkee kehitystilassa, koska `application.properties`-tiedostossa on rivi `%dev.quarkus.hibernate-orm.log.sql=true`, joka tulostaa jokaisen SQL-kyselyn lokiin.

### Ratkaisu: join fetch

`TapahtumaRepository` hakee paikan ja järjestäjän samalla kyselyllä:

```java
public List<Tapahtuma> listaaKaikki() {
    return list("select t from Tapahtuma t join fetch t.tapahtumapaikka join fetch t.jarjestaja "
            + "order by t.alkamisaika");
}
```

`join fetch` tekee yhden SQL-kyselyn, jossa on `JOIN`-liitokset, ja täyttää liitokset valmiiksi. Kyselyjä on aina yksi, oli tapahtumia kuinka monta tahansa.

Samaa periaatetta käytetään osallistujalistassa (`IlmoittautuminenRepository.listaaTapahtumalle`), joka hakee ilmoittautumiset käyttäjineen: `join fetch i.kayttaja`.

| Spring Data JPA | Quarkus / Panache |
|---|---|
| `@EntityGraph(attributePaths = {"tapahtumapaikka", "jarjestaja"})` repositorion metodissa | `join fetch` HQL-kyselyssä |
| `@Query("select t from Tapahtuma t join fetch t.tapahtumapaikka")` | sama HQL `list(...)`- tai `find(...)`-metodille |

Myös Quarkusissa voi käyttää JPA:n `@EntityGraph`-määrittelyjä, mutta `join fetch` on yksinkertaisin ja näkyy suoraan kyselyssä.

## 4.5 Migraatiot: Flyway

Springin kurssitehtävissä taulut luotiin usein asetuksella `spring.jpa.hibernate.ddl-auto=create`, jolloin Hibernate loi taulut entiteettien perusteella. Tässä projektissa taulut luo **Flyway** SQL-tiedostoista:

```
src/main/resources/db/migration/
  V1__perusrakenne.sql   taulut, rajoitteet ja indeksit
  V2__testidata.sql      testikäyttäjät ja -tapahtumat
```

```properties
# application.properties
quarkus.flyway.migrate-at-start=true
quarkus.hibernate-orm.schema-management.strategy=validate
```

- `migrate-at-start=true`: Flyway ajaa käynnistyksessä ne migraatiot, joita ei ole vielä ajettu. Ajetut migraatiot kirjataan tauluun `flyway_schema_history`.
- `strategy=validate`: Hibernate **ei** luo eikä muuta tauluja. Se vain tarkistaa, että taulut vastaavat entiteettejä. Jos eivät vastaa, sovellus ei käynnisty.

| Spring | Quarkus |
|---|---|
| `spring.jpa.hibernate.ddl-auto=create` | `quarkus.hibernate-orm.schema-management.strategy=drop-and-create` |
| `spring.jpa.hibernate.ddl-auto=validate` + Flyway | `strategy=validate` + `quarkus.flyway.migrate-at-start=true` |

**Tärkein sääntö:** jo ajettua migraatiotiedostoa ei saa muokata. Flyway tallentaa jokaisen ajetun tiedoston tarkistussumman, ja jos tiedosto muuttuu, käynnistys kaatuu. Muutokset tehdään aina uudella tiedostolla (`V3__...sql`).

Flyway hoitaa myös joitain asioita, joihin Hibernaten `ddl-auto` ei pysty. V1-migraatiossa on esimerkiksi `CHECK`-rajoitteet (`kapasiteetti > 0`), `ON DELETE CASCADE` ilmoittautumisille ja indeksit vierasavaimille.

## 4.6 Transaktiot ja rivilukko

Ilmoittautumisessa pitää tarkistaa, onko tapahtumassa vielä tilaa, ja tallentaa ilmoittautuminen. Jos kaksi käyttäjää ilmoittautuu yhtä aikaa viimeiseen paikkaan, molemmat voivat nähdä tarkistuksessa yhden vapaan paikan, ja tapahtuma ylittyy.

Ratkaisu on tehdä tarkistus ja tallennus **yhtenä transaktiona** ja lukita tapahtuman rivi transaktion ajaksi:

```java
@Transactional
public void ilmoittaudu(Long tapahtumaId, String kayttajatunnus) {
    Tapahtuma tapahtuma = tapahtumaRepository.haeLukiten(tapahtumaId); // rivilukko
    Kayttaja kayttaja = kayttajaRepository.haeTunnuksella(kayttajatunnus);

    if (ilmoittautuminenRepository.onIlmoittautunut(kayttaja.id, tapahtumaId)) {
        throw new IllegalStateException("Olet jo ilmoittautunut");
    }
    if (ilmoittautuneita(tapahtumaId) >= tapahtuma.enimmaisOsallistujat) {
        throw new IllegalStateException("Tapahtuma on täynnä");
    }
    Ilmoittautuminen uusi = new Ilmoittautuminen();
    uusi.kayttaja = kayttaja;
    uusi.tapahtuma = tapahtuma;
    uusi.ilmoittautumisaika = LocalDateTime.now();
    ilmoittautuminenRepository.persist(uusi);
}
```

```java
// TapahtumaRepository
public Tapahtuma haeLukiten(Long id) {
    return findById(id, LockModeType.PESSIMISTIC_WRITE);
}
```

- `@Transactional` (`jakarta.transaction.Transactional`) toimii kuten Springin `@Transactional`. Jos metodi heittää poikkeuksen, kaikki muutokset perutaan.
- `PESSIMISTIC_WRITE` lukitsee tapahtuman rivin tietokannassa (`SELECT ... FOR UPDATE` -tyyppinen lukko). Toinen samaan tapahtumaan ilmoittautuva pyyntö joutuu odottamaan, kunnes ensimmäinen transaktio on valmis. Sen jälkeen se näkee päivittyneen ilmoittautumismäärän.
- Lisäksi tietokannan `UNIQUE`-rajoite estää saman käyttäjän tuplailmoittautumisen, vaikka sovelluksen tarkistus pettäisi.

Tämä vastaa kurssin tehtävää 3.4 (Bank Transfer), jossa tilisiirron molemmat muutokset tehtiin yhdessä transaktiossa.

Springissä `@Transactional` tulee paketista `org.springframework.transaction.annotation`, Quarkusissa paketista `jakarta.transaction`. Käyttö on sama.

## Lähteitä

- [Quarkus: Simplified Hibernate ORM with Panache](https://quarkus.io/guides/hibernate-orm-panache)
- [Quarkus: Using Hibernate ORM and Jakarta Persistence](https://quarkus.io/guides/hibernate-orm)
- [Quarkus: Using Flyway](https://quarkus.io/guides/flyway)
- [Quarkus: Using transactions](https://quarkus.io/guides/transaction)
