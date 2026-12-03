package fi.projektityo.tapahtumat;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.List;

@ApplicationScoped
public class TapahtumaRepository implements PanacheRepository<Tapahtuma> {

  public Tapahtumapaikka haePaikka(Long id) {
    return getEntityManager().find(Tapahtumapaikka.class, id);
  }

  // "join fetch" hakee paikan ja järjestäjän samalla kyselyllä (ei N+1-ongelmaa).
  // Vrt. kurssin @EntityGraph Pankkijärjestelmän TiliRepositoryssa.
  public List<Tapahtuma> listaaKaikki() {
    return list(
      "select t from Tapahtuma t join fetch t.tapahtumapaikka join fetch t.jarjestaja " +
        "order by t.alkamisaika"
    );
  }

  public Tapahtuma hae(Long id) {
    return find(
      "select t from Tapahtuma t join fetch t.tapahtumapaikka join fetch t.jarjestaja " +
        "where t.id = ?1",
      id
    ).firstResult();
  }

  // Lukitsee rivin, kunnes transaktio päättyy. Estää kahta käyttäjää viemästä viimeistä paikkaa yhtä aikaa.
  public Tapahtuma haeLukiten(Long id) {
    return findById(id, LockModeType.PESSIMISTIC_WRITE);
  }
}
