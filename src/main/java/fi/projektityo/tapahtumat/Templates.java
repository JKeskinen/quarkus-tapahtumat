package fi.projektityo.tapahtumat;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import java.util.List;

// Jokainen metodi on yksi HTML-sivu kansiossa templates/. Parametrit ovat sivulle annettavat tiedot.
//   Springissä:   model.addAttribute("tapahtumat", lista); return "tapahtumat";
//   Quarkusissa:  return Templates.tapahtumat(lista);
@CheckedTemplate
public class Templates {

  public static native TemplateInstance tapahtumat(List<Tapahtuma> tapahtumat); // tapahtumat.html

  public static native TemplateInstance tapahtuma(
    Tapahtuma tapahtuma,
    long ilmoittautuneita,
    boolean yllapitaja,
    List<Ilmoittautuminen> osallistujat,
    String virhe
  );

  public static native TemplateInstance kirjaudu(); // kirjaudu.html
}
