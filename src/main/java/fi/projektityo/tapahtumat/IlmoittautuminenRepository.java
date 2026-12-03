package fi.projektityo.tapahtumat;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class IlmoittautuminenRepository
  implements PanacheRepository<Ilmoittautuminen>
{

  public long laskeTapahtumalle(Long tapahtumaId) {
    return count("tapahtuma.id", tapahtumaId);
  }

  public boolean onIlmoittautunut(Long kayttajaId, Long tapahtumaId) {
    return (
      count("kayttaja.id = ?1 and tapahtuma.id = ?2", kayttajaId, tapahtumaId) >
      0
    );
  }

  public List<Ilmoittautuminen> listaaTapahtumalle(Long tapahtumaId) {
    return list(
      "select i from Ilmoittautuminen i join fetch i.kayttaja " +
        "where i.tapahtuma.id = ?1 order by i.ilmoittautumisaika",
      tapahtumaId
    );
  }
}
