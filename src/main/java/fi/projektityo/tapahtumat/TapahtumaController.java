package fi.projektityo.tapahtumat;

import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.vertx.http.runtime.security.FormAuthenticationMechanism;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

// Spring -> Quarkus:
//   @Controller           -> @Path("/") luokalla
//   @GetMapping("/x")     -> @GET + @Path("/x")
//   @PathVariable         -> @PathParam
//   return "tapahtumat"   -> return Templates.tapahtumat(...)
@Path("/")
@Produces(MediaType.TEXT_HTML)
public class TapahtumaController {

  @Inject
  TapahtumaService tapahtumaService;

  @Inject
  SecurityIdentity identity; // kirjautunut käyttäjä

  @GET
  public Response etusivu() {
    return Response.seeOther(URI.create("/tapahtumat")).build(); // = return "redirect:/tapahtumat"
  }

  @GET
  @Path("/tapahtumat")
  public TemplateInstance tapahtumat() {
    return Templates.tapahtumat(tapahtumaService.listaa());
  }

  @GET
  @Path("/tapahtumat/{id}")
  public TemplateInstance tapahtuma(
    @PathParam("id") Long id,
    @QueryParam("virhe") String virhe
  ) {
    Tapahtuma tapahtuma = tapahtumaService.hae(id);
    if (tapahtuma == null) {
      throw new NotFoundException(); // HTTP 404
    }
    return Templates.tapahtuma(
      tapahtuma,
      tapahtumaService.ilmoittautuneita(id),
      identity.hasRole("YLLAPITAJA"),
      tapahtumaService.osallistujat(id),
      virhe
    );
  }

  @GET
  @Path("/kirjaudu")
  public TemplateInstance kirjaudu() {
    return Templates.kirjaudu();
  }

  @POST
  @Authenticated // vain kirjautuneille
  @Path("/tapahtumat/{id}/ilmoittaudu")
  public Response ilmoittaudu(@PathParam("id") Long id) {
    try {
      tapahtumaService.ilmoittaudu(id, identity.getPrincipal().getName());
    } catch (IllegalStateException e) {
      String virhe = URLEncoder.encode(e.getMessage(), StandardCharsets.UTF_8);
      return Response.seeOther(
        URI.create("/tapahtumat/" + id + "?virhe=" + virhe)
      ).build();
    }
    return Response.seeOther(URI.create("/tapahtumat/" + id)).build();
  }

  @POST
  @Authenticated
  @Path("/kirjaudu-ulos")
  public Response kirjauduUlos() {
    FormAuthenticationMechanism.logout(identity); // poistaa kirjautumisevästeen
    return Response.seeOther(URI.create("/tapahtumat")).build();
  }
}
