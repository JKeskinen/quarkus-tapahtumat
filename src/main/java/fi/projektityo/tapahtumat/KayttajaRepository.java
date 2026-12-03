package fi.projektityo.tapahtumat;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

// PanacheRepository = Springin JpaRepository. Valmiina mm. listAll(), findById(), persist(), count().
@ApplicationScoped
public class KayttajaRepository implements PanacheRepository<Kayttaja> {

    public Kayttaja haeTunnuksella(String kayttajatunnus) {
        return find("kayttajatunnus", kayttajatunnus).firstResult();
    }
}
