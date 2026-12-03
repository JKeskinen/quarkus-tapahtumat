package fi.projektityo.tapahtumat;

import io.quarkus.arc.Arc;
import io.quarkus.qute.TemplateGlobal;
import io.quarkus.security.identity.SecurityIdentity;

// Tiedot, jotka ovat käytössä jokaisella sivulla ilman, että ne annetaan Templates-metodille.
@TemplateGlobal
public class Globaalit {

  // Kirjautuneen käyttäjän tunnus, tai null jos kukaan ei ole kirjautunut.
  static String kayttaja() {
    SecurityIdentity identity = Arc.container()
      .instance(SecurityIdentity.class)
      .get();
    return identity.isAnonymous() ? null : identity.getPrincipal().getName();
  }
}
