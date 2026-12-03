# 3. Reitit ja JSON-rajapinta

Springissä reitit tehtiin Spring MVC:n annotaatioilla (`@GetMapping`, `@PostMapping`). Quarkus käyttää Java-maailman standardia **Jakarta RESTiä** (entinen JAX-RS). Quarkusin toteutus siitä on nimeltään *Quarkus REST*. Annotaatiot ovat eri nimisiä, mutta ajatus on täsmälleen sama: luokka on kontrolleri, metodi on reitti ja paluuarvo on vastaus.

Sovelluksessa on kaksi kontrolleria:

| Luokka | Osoitteet | Palauttaa | Springissä |
|---|---|---|---|
| `TapahtumaController` | `/tapahtumat`, `/kirjaudu`, … | HTML-sivuja (luku 2) | `@Controller` |
| `TapahtumaApiController` | `/api/tapahtumat/...` | JSONia | `@RestController` |

Molemmat kutsuvat samaa palvelukerrosta (`TapahtumaService`), joten sovelluslogiikka on yhdessä paikassa.

## 3.1 Annotaatiot rinnakkain

| Spring | Quarkus (Jakarta REST) |
|---|---|
| `@RestController` | `@Path("/...")` luokalla + `@Produces(MediaType.APPLICATION_JSON)` |
| `@RequestMapping("/api/tapahtumat")` | `@Path("/api/tapahtumat")` |
| `@GetMapping("/{id}")` | `@GET` + `@Path("/{id}")` |
| `@PostMapping` / `@DeleteMapping` | `@POST` / `@DELETE` |
| `@PathVariable Long id` | `@PathParam("id") Long id` |
| `@RequestParam String q` | `@QueryParam("q") String q` |
| `@RequestBody @Valid Uusi uusi` | `@Valid Uusi uusi` (rungolle ei tarvita annotaatiota) |
| `ResponseEntity.status(201).body(x)` | `Response.status(201).entity(x).build()` |
| `@Autowired` | `@Inject` |
| `@Service` | `@ApplicationScoped` |

Kaksi eroa kannattaa huomata:

- **HTTP-metodi ja polku ovat erillisiä annotaatioita.** Springissä `@GetMapping` sisältää sekä HTTP-metodin että polun. Jakarta RESTissä ne ovat erillisiä annotaatioita (`@GET` ja `@Path`).
- **Pyynnön runko tunnistetaan ilman annotaatiota.** Parametri, jolla ei ole `@PathParam`- tai `@QueryParam`-annotaatiota, on pyynnön runko. Springin `@RequestBody`a ei tarvita.

## 3.2 JSON-kontrolleri

Lyhennetty versio tiedostosta `TapahtumaApiController.java`:

```java
@Path("/api/tapahtumat")
@Produces(MediaType.APPLICATION_JSON)
public class TapahtumaApiController {

  @Inject
  TapahtumaService tapahtumaService;

  @Inject
  SecurityIdentity identity; // kirjautunut käyttäjä (vrt. Springin Principal / Authentication)

  @GET
  public List<TapahtumaJson> listaa() {
    return tapahtumaService.listaa().stream().map(TapahtumaJson::tapahtumasta).toList();
  }

  @GET
  @Path("/{id}")
  public TapahtumaJson hae(@PathParam("id") Long id) {
    Tapahtuma tapahtuma = tapahtumaService.hae(id);
    if (tapahtuma == null) {
      throw new NotFoundException(); // Quarkus muuttaa tämän vastaukseksi 404
    }
    return TapahtumaJson.tapahtumasta(tapahtuma);
  }

  @POST
  @Authenticated // vain kirjautuneille (luku 5)
  @Consumes(MediaType.APPLICATION_JSON)
  public Response luo(@Valid UusiTapahtuma uusi) {
    Tapahtuma tapahtuma = tapahtumaService.luo(uusi, identity.getPrincipal().getName());
    return Response.status(201).entity(TapahtumaJson.tapahtumasta(tapahtuma)).build();
  }
}
```

Kun metodi palauttaa tavallisen Java-olion tai listan, Quarkus muuttaa sen JSONiksi Jacksonilla (laajennus `quarkus-rest-jackson`). Tämä toimii samoin kuin Springissä. Myös `LocalDateTime` muuttuu ISO-muotoiseksi merkkijonoksi (`"2027-01-15T10:00:00"`) ilman lisäasetuksia.

### Rajapinnan reitit

| Pyyntö | Kuka saa | Vastaus |
|---|---|---|
| `GET /api/tapahtumat` | kaikki | 200 ja lista |
| `GET /api/tapahtumat/{id}` | kaikki | 200, tai 404 jos ei löydy |
| `POST /api/tapahtumat` | kirjautunut | 201 ja luotu tapahtuma, tai 400 jos syöte on virheellinen |
| `POST /api/tapahtumat/{id}/ilmoittautumiset` | kirjautunut | 201, tai 409 jos tapahtuma on täynnä tai on jo ilmoittauduttu |
| `DELETE /api/tapahtumat/{id}` | järjestäjä tai ylläpitäjä | 204, 403 tai 404 |

Kaikkia reittejä voi kokeilla skriptillä [esimerkit.sh](../esimerkit.sh) (ks. README).

## 3.3 Miksi entiteettiä ei palauteta suoraan

Olisi helppoa kirjoittaa `public List<Tapahtuma> listaa()` ja antaa Jacksonin muuttaa entiteetit JSONiksi. Siinä on kaksi ongelmaa:

1. **Tietovuoto.** `Tapahtuma.jarjestaja` on `Kayttaja`-entiteetti, jossa on kenttä `salasananTiiviste`. Jackson kirjoittaisi senkin vastaukseen.
2. **Laiskat liitokset.** Liitokset on merkitty `FetchType.LAZY` (luku 4). Jackson yrittäisi lukea niitä ja aiheuttaisi joko lisäkyselyjä tai virheen.

Siksi vastaukselle on oma `record`, joka vastaa Springin DTO-luokkaa:

```java
public record TapahtumaJson(Long id, String otsikko, String kuvaus, LocalDateTime alkamisaika,
                            int enimmaisOsallistujat, String tapahtumapaikka, String jarjestaja) {
  static TapahtumaJson tapahtumasta(Tapahtuma t) {
    return new TapahtumaJson(t.id, t.otsikko, t.kuvaus, t.alkamisaika,
        t.enimmaisOsallistujat, t.tapahtumapaikka.nimi, t.jarjestaja.kayttajatunnus);
  }
}
```

Recordit on tässä projektissa kirjoitettu kontrolleriluokan sisään, jotta tiedostoja on vähemmän. Isommassa projektissa ne olisivat omissa tiedostoissaan, koska nyt palvelukerros viittaa kontrolleriin (`TapahtumaApiController.UusiTapahtuma`).

## 3.4 Virheet ja HTTP-tilakoodit

Springissä virheet hoidetaan usein `ResponseStatusException`illa tai `@ControllerAdvice`-luokalla. Quarkusissa on kaksi yhtä helppoa tapaa:

**1. Heitä valmis poikkeus.** Jakarta RESTin poikkeukset muuttuvat automaattisesti oikeaksi tilakoodiksi:

| Poikkeus | Tilakoodi |
|---|---|
| `NotFoundException` | 404 |
| `ForbiddenException` | 403 |
| `BadRequestException` | 400 |

Näin tehdään esimerkiksi palvelun `poista`-metodissa (luku 5).

**2. Palauta `Response` itse.** Tällä tavalla vastaukseen saa oman JSON-virheilmoituksen:

```java
try {
  tapahtumaService.ilmoittaudu(id, identity.getPrincipal().getName());
  return Response.status(201).entity(Map.of("viesti", "Ilmoittautuminen onnistui")).build();
} catch (IllegalStateException e) {
  return Response.status(409).entity(Map.of("virhe", e.getMessage())).build();
}
```

Vastaus näyttää tältä:

```json
{"virhe":"Olet jo ilmoittautunut"}
```

Syötteiden tarkistuksen virheet (400) käsitellään luvussa 6.

## Lähteitä

- [Quarkus: Writing REST services with Quarkus REST](https://quarkus.io/guides/rest)
- [Quarkus: Writing JSON REST services](https://quarkus.io/guides/rest-json)
