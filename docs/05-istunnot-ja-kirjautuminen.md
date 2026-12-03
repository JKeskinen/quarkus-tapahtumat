# 5. Istunnot, kirjautuminen ja roolit

Tämä luku on sovelluksen tärkein ero Springiin. Kurssilla Spring Security piti kirjautuneen käyttäjän tiedot **palvelimen muistissa olevassa istunnossa** (`HttpSession`), ja selaimelle annettiin vain istuntotunniste evästeessä `JSESSIONID`. Quarkusin lomakekirjautumisessa **palvelimella ei ole istuntoa ollenkaan**. Kirjautumistieto kulkee salattuna evästeessä.

## 5.1 Käyttäjät tietokannasta

Laajennus `quarkus-security-jpa` lukee käyttäjät suoraan entiteetistä. Annotaatiot kertovat, mistä kentistä tunnus, salasana ja rooli löytyvät:

```java
@Entity
@Table(name = "kayttajat")
@UserDefinition                          // kirjautuessa käyttäjä haetaan tästä taulusta
public class Kayttaja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Username
    public String kayttajatunnus;

    @Password(PasswordType.MCF)          // bcrypt-tiiviste
    @Column(name = "salasanan_tiiviste")
    public String salasananTiiviste;

    @Roles                               // KAYTTAJA tai YLLAPITAJA
    public String rooli;
}
```

| Spring Security | Quarkus |
|---|---|
| Oma `UserDetailsService`, joka hakee käyttäjän repositoriosta | `@UserDefinition` entiteetissä, ei omaa luokkaa |
| `PasswordEncoder`-bean (`BCryptPasswordEncoder`) | `@Password(PasswordType.MCF)` |
| `user.getAuthorities()` | `@Roles`-kenttä |

### Salasanojen tiivisteet

Salasanoja ei tallenneta selväkielisinä. Tietokannassa on bcrypt-tiiviste:

```sql
-- V2__testidata.sql
('matti', '$2a$10$g.XCFg526nbI.uCoX5Ecw.HZf0W1YcVCXQdPR3vVrwx3Q5e9Qa94W', 'KAYTTAJA')
```

`MCF` (*Modular Crypt Format*) tarkoittaa, että tiivisteen alku kertoo algoritmin: `$2a$` on bcrypt ja `10` on kustannuskerroin. Lopussa ovat suola ja itse tiiviste. Kirjautuessa Quarkus laskee annetusta salasanasta tiivisteen samalla suolalla ja vertaa tuloksia.

Uuden tiivisteen saa koodissa luokalla `BcryptUtil`. Testeissä sillä myös tarkistetaan, että salasana on tallennettu tiivisteenä:

```java
String tiiviste = BcryptUtil.bcryptHash("matti123");               // uusi tiiviste
boolean oikein = BcryptUtil.matches("matti123", matti.salasananTiiviste); // tarkistus
```

## 5.2 Lomakekirjautuminen

Asetukset ovat tiedostossa `application.properties`:

```properties
quarkus.http.auth.form.enabled=true
quarkus.http.auth.form.login-page=/kirjaudu
quarkus.http.auth.form.error-page=/kirjaudu
quarkus.http.auth.form.landing-page=/tapahtumat
quarkus.http.auth.form.http-only-cookie=true
```

Kirjautumislomakkeen osoite ja kenttien nimet ovat Quarkusin määräämät:

```html
<form method="post" action="/j_security_check">
    <input name="j_username" placeholder="Käyttäjätunnus">
    <input name="j_password" type="password" placeholder="Salasana">
    <button type="submit">Kirjaudu</button>
</form>
```

| Spring Security | Quarkus |
|---|---|
| `http.formLogin().loginPage("/login")` | `quarkus.http.auth.form.login-page=/kirjaudu` |
| Lomake lähetetään osoitteeseen `/login`, kentät `username` ja `password` | Osoite `/j_security_check`, kentät `j_username` ja `j_password` |
| `defaultSuccessUrl("/")` | `quarkus.http.auth.form.landing-page` |
| `http.logout()` | Oma reitti, joka kutsuu `FormAuthenticationMechanism.logout(identity)` |

### Mitä kirjautuessa tapahtuu

1. Selain lähettää tunnuksen ja salasanan osoitteeseen `/j_security_check`.
2. Quarkus hakee käyttäjän taulusta `kayttajat` ja vertaa salasanaa bcrypt-tiivisteeseen.
3. Jos salasana on oikein, Quarkus luo evästeen `quarkus-credential` ja ohjaa selaimen landing-sivulle (302).
4. Jos salasana on väärin, selain ohjataan error-sivulle (tässä sama kuin kirjautumissivu).

Vastaus näyttää tältä (`curl -i`):

```
HTTP/1.1 302 Found
location: http://localhost:8080/tapahtumat
set-cookie: quarkus-credential=DDFumLIkq+OPfKrv...; Path=/; HTTPOnly; SameSite=Strict
```

## 5.3 Miten kirjautuminen säilyy pyyntöjen välillä

HTTP on tilaton: jokainen pyyntö on erillinen, eikä palvelin muista edellistä pyyntöä. Kirjautuneen käyttäjän tila pitää siis kuljettaa jokaisen pyynnön mukana.

**Spring (kurssi):** kirjautumistiedot ovat palvelimen muistissa istuntona. Selain lähettää jokaisessa pyynnössä evästeen `JSESSIONID`, ja palvelin hakee sillä istunnon muistista.

**Quarkus (tämä projekti):** palvelin ei tallenna mitään. Evästeessä `quarkus-credential` on **salattuna** käyttäjätunnus ja evästeen vanhenemisaika. Jokaisessa pyynnössä Quarkus purkaa evästeen omalla salausavaimellaan ja tarkistaa, onko se vanhentunut. Jos ei ole, pyyntö on käyttäjän nimissä.

| | Spring `HttpSession` | Quarkus lomakekirjautuminen |
|---|---|---|
| Missä tieto on | Palvelimen muistissa | Selaimen evästeessä, salattuna |
| Mitä evästeessä on | Pelkkä satunnainen tunniste | Käyttäjätunnus ja vanhenemisaika, salattuna |
| Palvelimen uudelleenkäynnistys | Istunnot katoavat (ellei niitä tallenneta muualle) | Kirjautumiset säilyvät, **jos salausavain on sama** |
| Useampi palvelinkopio | Tarvitaan jaettu istuntovarasto tai "sticky session" | Toimii suoraan, kunhan kaikilla on sama avain |
| Uloskirjautuminen | Istunto mitätöidään palvelimella | Eväste poistetaan selaimesta |

Evästeen voimassaolo on oletuksena 30 minuuttia viimeisestä pyynnöstä (`quarkus.http.auth.form.timeout`). Quarkus uusii evästeen aktiivisen käytön aikana, joten aktiivinen käyttäjä pysyy kirjautuneena.

Kontrollerissa kirjautunut käyttäjä saadaan injektoimalla `SecurityIdentity`:

```java
@Inject
SecurityIdentity identity;

String tunnus = identity.getPrincipal().getName();  // vrt. Springin Principal.getName()
boolean yllapitaja = identity.hasRole("YLLAPITAJA");
boolean kirjautumaton = identity.isAnonymous();
```

### Salausavain

Evästeen salausavain asetetaan asetuksella `quarkus.http.auth.session.encryption-key`. Jos avainta ei ole asetettu, Quarkus arpoo uuden avaimen jokaisella käynnistyksellä ja kirjoittaa lokiin varoituksen:

```
WARN  [io.quarkus.vertx.http.runtime.security.FormAuthenticationMechanism]
      Encryption key was not specified for persistent FORM auth, using temporary key ...
```

Silloin kaikki kirjautumiset katkeavat, kun sovellus käynnistyy uudelleen, koska vanhoja evästeitä ei voi enää purkaa. Tuotannossa avain kannattaa lukea ympäristömuuttujasta (vähintään 16 merkkiä):

```properties
%prod.quarkus.http.auth.session.encryption-key=${SESSION_KEY}
```

Tässä projektissa rivi on `application.properties`-tiedostossa. Docker Compose antaa avaimen tiedostossa `docker-compose.yml` (paikallisen demon arvo), ja Rahdissa se luetaan Secretistä `sovellus` (ks. `rahti/sovellus.yaml`). Kehitys- ja testitilassa avainta ei tarvita, koska kirjautumisten katkeaminen uudelleenkäynnistyksessä ei siellä haittaa.

### Uloskirjautuminen

```java
@POST
@Authenticated
@Path("/kirjaudu-ulos")
public Response kirjauduUlos() {
    FormAuthenticationMechanism.logout(identity); // poistaa kirjautumisevästeen
    return Response.seeOther(URI.create("/tapahtumat")).build();
}
```

`logout` lähettää selaimelle ohjeen poistaa eväste. **Tärkeä ero Springiin:** koska palvelimella ei ole istuntoa, palvelin ei voi mitätöidä evästettä. Jos joku on ehtinyt kopioida evästeen ennen uloskirjautumista, kopio toimii, kunnes se vanhenee. Springissä istunnon mitätöinti palvelimella tekee myös kopioidusta `JSESSIONID`:stä hyödyttömän.

## 5.4 Suojautuminen hyökkäyksiltä

### Evästeen asetukset

Kirjautumisevästeellä on nämä asetukset (näkyvät `set-cookie`-otsakkeessa):

| Asetus | Arvo | Mitä se tekee |
|---|---|---|
| `HttpOnly` | päällä (`http-only-cookie=true`) | Sivun JavaScript ei pysty lukemaan evästettä. XSS-haavoittuvuuden kautta evästettä ei siis voi varastaa. |
| `SameSite` | `Strict` (Quarkusin oletus) | Selain lähettää evästeen vain, kun pyyntö tulee samalta sivustolta. |
| `Secure` | ei päällä | Eväste lähetettäisiin vain HTTPS-yhteydellä. Paikallisessa kehityksessä käytetään HTTP:tä, joten lippua ei ole asetettu. Tuotannossa HTTPS:n kanssa se pitäisi asettaa. |

### Mitä jos eväste vuotaa

Eväste vastaa kirjautumista. Jos joku saa sen käsiinsä, hän voi tehdä pyyntöjä käyttäjän nimissä, kunnes eväste vanhenee. Uloskirjautuminen ei auta, koska palvelin ei voi mitätöidä evästettä (luku 5.3). Siksi `HttpOnly` on tärkeä, ja tuotannossa liikenteen pitää kulkea HTTPS:llä (`Secure`).

### CSRF

CSRF-hyökkäyksessä (*Cross-Site Request Forgery*) toinen sivusto saa käyttäjän selaimen lähettämään pyynnön tähän sovellukseen, esimerkiksi piilotetulla lomakkeella. Jos selain liittäisi pyyntöön kirjautumisevästeen, pyyntö tehtäisiin käyttäjän nimissä.

**Spring Security** estää CSRF:n oletuksena **CSRF-tokenilla**. Jokaisessa lomakkeessa on piilokenttä `_csrf`, ja palvelin hylkää POST-pyynnöt, joissa tokenia ei ole.

**Quarkusin lomakekirjautuminen ei lisää CSRF-tokenia automaattisesti.** Tässä projektissa suojaus perustuu evästeen asetukseen `SameSite=Strict`:

- Kun pyyntö tulee toiselta sivustolta, selain ei liitä siihen `quarkus-credential`-evästettä.
- Ilman evästettä pyyntö on kirjautumaton, ja `@Authenticated`-reitti ohjaa sen kirjautumissivulle. Hyökkäys ei siis onnistu.

`SameSite` on hyvä suoja nykyselaimissa, mutta sillä on rajoituksensa:

- "Sama sivusto" tarkoittaa samaa rekisteröitävää verkkotunnusta. Jos samassa verkkotunnuksessa on muiden ylläpitämiä sovelluksia, SameSite ei suojaa niiltä.
- Suojaus on kokonaan selaimen varassa.

Vahvempi suoja olisi CSRF-token, ja Quarkusissa sen saa laajennuksella `quarkus-rest-csrf` (vrt. Springin `_csrf`-piilokenttä). Sitä ei ole tässä projektissa otettu käyttöön.

## 5.5 Roolit ja oikeudet

Käyttäjillä on rooli `KAYTTAJA` tai `YLLAPITAJA` (kenttä `@Roles`).

### Vain kirjautuneille

```java
@POST
@Authenticated           // vrt. Springin .authenticated() tai @PreAuthorize("isAuthenticated()")
@Path("/{id}/ilmoittautumiset")
public Response ilmoittaudu(@PathParam("id") Long id) { ... }
```

| Spring | Quarkus |
|---|---|
| `@PreAuthorize("isAuthenticated()")` | `@Authenticated` |
| `@Secured("ROLE_ADMIN")` / `@PreAuthorize("hasRole('ADMIN')")` | `@RolesAllowed("YLLAPITAJA")` |
| `permitAll()` | `@PermitAll` tai ei annotaatiota |

Springissä roolien eteen lisätään usein etuliite `ROLE_`. Quarkusissa etuliitettä ei ole, vaan rooli on sellaisenaan (`YLLAPITAJA`).

### Vain omat tapahtumat

Käyttäjä saa poistaa vain oman tapahtumansa, ylläpitäjä minkä tahansa. Tätä ei voi ilmaista pelkällä annotaatiolla, koska sääntö riippuu tietokannan tiedosta. Siksi tarkistus on palvelukerroksessa:

```java
@Transactional
public void poista(Long id, String kayttajatunnus, boolean yllapitaja) {
    Tapahtuma tapahtuma = tapahtumaRepository.hae(id);
    if (tapahtuma == null) {
        throw new NotFoundException();   // 404
    }
    if (!yllapitaja && !tapahtuma.jarjestaja.kayttajatunnus.equals(kayttajatunnus)) {
        throw new ForbiddenException();  // 403
    }
    tapahtumaRepository.delete(tapahtuma);
}
```

Kun matti yrittää poistaa maijan tapahtuman, vastaus on `403 Forbidden` (esimerkit.sh, vaihe 7).

### Näkymän osien piilottaminen roolin mukaan

Tapahtumasivulla osallistujalista näytetään vain ylläpitäjälle. Kontrolleri antaa sivulle tiedon roolista, ja sivupohja näyttää osan vain, jos ehto on tosi:

```java
return Templates.tapahtuma(tapahtuma, ilmoittautuneita, identity.hasRole("YLLAPITAJA"), osallistujat, virhe);
```

```html
{#if yllapitaja}
<h2>Osallistujat</h2>
...
{/if}
```

Springin Thymeleafissa sama tehtäisiin `sec:authorize="hasRole('ADMIN')"`-attribuutilla.

Yläpalkissa näkyvä kirjautuneen käyttäjän nimi tulee luokasta `Globaalit`. `@TemplateGlobal`-annotaatio tekee siitä käytettävän kaikilla sivuilla ilman, että jokainen kontrolleri antaa sen erikseen.

## 5.6 Karikko: JSON-rajapinta ja 302

Lomakekirjautuminen on tehty selaimille. Kun kirjautumaton käyttäjä yrittää käyttää suojattua reittiä, Quarkus ohjaa hänet kirjautumissivulle (302). Tämä tapahtuu myös JSON-rajapinnassa, vaikka ohjelmallinen asiakas odottaisi vastausta `401 Unauthorized` (esimerkit.sh, vaihe 9). Pelkästään ohjelmien käyttämässä rajapinnassa kirjautuminen tehtäisiin yleensä tokenilla, esim. JWT:llä (laajennus `quarkus-smallrye-jwt`).

## Lähteitä

- [Quarkus: Authentication mechanisms (Form-based authentication)](https://quarkus.io/guides/security-authentication-mechanisms)
- [Quarkus: Jakarta Persistence identity provider (security-jpa)](https://quarkus.io/guides/security-jpa)
- [Quarkus: Cross-Site Request Forgery prevention](https://quarkus.io/guides/security-csrf-prevention)
- [MDN: SameSite cookies](https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers/Set-Cookie#samesitesamesite-value)
