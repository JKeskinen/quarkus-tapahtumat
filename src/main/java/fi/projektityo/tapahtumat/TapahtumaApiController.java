package fi.projektityo.tapahtumat;

import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

// JSON-rajapinta. Spring -> Quarkus:
//   @RestController + @RequestMapping("/api/tapahtumat") -> @Path + @Produces(JSON)
//   @RequestBody @Valid UusiTapahtuma                     -> @Valid UusiTapahtuma
//   ResponseEntity                                       -> Response
@Path("/api/tapahtumat")
@Produces(MediaType.APPLICATION_JSON)
public class TapahtumaApiController {

  // Vastauksen muoto. Entiteettiä ei palauteta suoraan, koska mukaan tulisi salasanan tiiviste.
  public record TapahtumaJson(
    Long id,
    String otsikko,
    String kuvaus,
    LocalDateTime alkamisaika,
    int enimmaisOsallistujat,
    String tapahtumapaikka,
    String jarjestaja
  ) {
    static TapahtumaJson tapahtumasta(Tapahtuma t) {
      return new TapahtumaJson(
        t.id,
        t.otsikko,
        t.kuvaus,
        t.alkamisaika,
        t.enimmaisOsallistujat,
        t.tapahtumapaikka.nimi,
        t.jarjestaja.kayttajatunnus
      );
    }
  }

  // POST-pyynnön runko. Virheellinen syöte -> HTTP 400 ja JSON-virheilmoitus.
  public record UusiTapahtuma(
    @NotBlank(message = "Otsikko puuttuu") @Size(
      max = 100,
      message = "Otsikko saa olla enintään 100 merkkiä"
    ) String otsikko,
    @Size(
      max = 2000,
      message = "Kuvaus saa olla enintään 2000 merkkiä"
    ) String kuvaus,
    @NotNull(message = "Alkamisaika puuttuu") @Future(
      message = "Alkamisajan pitää olla tulevaisuudessa"
    ) LocalDateTime alkamisaika,
    @Positive(
      message = "Osallistujia pitää olla vähintään yksi"
    ) int enimmaisOsallistujat,
    @NotNull(message = "Tapahtumapaikka puuttuu") Long tapahtumapaikkaId
  ) {}

  @Inject
  TapahtumaService tapahtumaService;

  @Inject
  SecurityIdentity identity;

  @GET
  public List<TapahtumaJson> listaa() {
    return tapahtumaService
      .listaa()
      .stream()
      .map(TapahtumaJson::tapahtumasta)
      .toList();
  }

  @GET
  @Path("/{id}")
  public TapahtumaJson hae(@PathParam("id") Long id) {
    Tapahtuma tapahtuma = tapahtumaService.hae(id);
    if (tapahtuma == null) {
      throw new NotFoundException();
    }
    return TapahtumaJson.tapahtumasta(tapahtuma);
  }

  @POST
  @Authenticated
  @Consumes(MediaType.APPLICATION_JSON)
  public Response luo(@Valid UusiTapahtuma uusi) {
    try {
      Tapahtuma tapahtuma = tapahtumaService.luo(
        uusi,
        identity.getPrincipal().getName()
      );
      return Response.status(201)
        .entity(TapahtumaJson.tapahtumasta(tapahtuma))
        .build();
    } catch (IllegalArgumentException e) {
      return Response.status(400)
        .entity(Map.of("virhe", e.getMessage()))
        .build();
    }
  }

  @POST
  @Authenticated
  @Path("/{id}/ilmoittautumiset")
  public Response ilmoittaudu(@PathParam("id") Long id) {
    try {
      tapahtumaService.ilmoittaudu(id, identity.getPrincipal().getName());
      return Response.status(201)
        .entity(Map.of("viesti", "Ilmoittautuminen onnistui"))
        .build();
    } catch (IllegalStateException e) {
      return Response.status(409)
        .entity(Map.of("virhe", e.getMessage()))
        .build(); // täynnä / jo ilmoittauduttu
    }
  }

  @DELETE
  @Authenticated
  @Path("/{id}")
  public Response poista(@PathParam("id") Long id) {
    tapahtumaService.poista(
      id,
      identity.getPrincipal().getName(),
      identity.hasRole("YLLAPITAJA")
    );
    return Response.noContent().build(); // 204
  }
}
