package fi.projektityo.tapahtumat;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import java.time.LocalDateTime;
import java.util.List;

// Springissä @Service, Quarkusissa @ApplicationScoped. @Inject = @Autowired.
@ApplicationScoped
public class TapahtumaService {

  @Inject
  TapahtumaRepository tapahtumaRepository;

  @Inject
  IlmoittautuminenRepository ilmoittautuminenRepository;

  @Inject
  KayttajaRepository kayttajaRepository;

  public List<Tapahtuma> listaa() {
    return tapahtumaRepository.listaaKaikki();
  }

  public Tapahtuma hae(Long id) {
    return tapahtumaRepository.hae(id);
  }

  public long ilmoittautuneita(Long tapahtumaId) {
    return ilmoittautuminenRepository.laskeTapahtumalle(tapahtumaId);
  }

  public List<Ilmoittautuminen> osallistujat(Long tapahtumaId) {
    return ilmoittautuminenRepository.listaaTapahtumalle(tapahtumaId);
  }

  @Transactional
  public void ilmoittaudu(Long tapahtumaId, String kayttajatunnus) {
    Tapahtuma tapahtuma = tapahtumaRepository.haeLukiten(tapahtumaId);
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

  @Transactional
  public Tapahtuma luo(
    TapahtumaApiController.UusiTapahtuma uusi,
    String kayttajatunnus
  ) {
    Tapahtumapaikka paikka = tapahtumaRepository.haePaikka(
      uusi.tapahtumapaikkaId()
    );
    if (paikka == null) {
      throw new IllegalArgumentException("Tapahtumapaikkaa ei löydy");
    }
    Tapahtuma tapahtuma = new Tapahtuma();
    tapahtuma.otsikko = uusi.otsikko();
    tapahtuma.kuvaus = uusi.kuvaus();
    tapahtuma.alkamisaika = uusi.alkamisaika();
    tapahtuma.enimmaisOsallistujat = uusi.enimmaisOsallistujat();
    tapahtuma.tapahtumapaikka = paikka;
    tapahtuma.jarjestaja = kayttajaRepository.haeTunnuksella(kayttajatunnus);
    tapahtumaRepository.persist(tapahtuma);
    return tapahtuma;
  }

  // Järjestäjä voi poistaa oman tapahtumansa, ylläpitäjä minkä tahansa.
  // Ilmoittautumiset poistuvat tietokannan ON DELETE CASCADE -säännöllä (V1-migraatio).
  @Transactional
  public void poista(Long id, String kayttajatunnus, boolean yllapitaja) {
    Tapahtuma tapahtuma = tapahtumaRepository.hae(id);
    if (tapahtuma == null) {
      throw new NotFoundException(); // HTTP 404
    }
    if (
      !yllapitaja && !tapahtuma.jarjestaja.kayttajatunnus.equals(kayttajatunnus)
    ) {
      throw new ForbiddenException(); // HTTP 403
    }
    tapahtumaRepository.delete(tapahtuma);
  }
}
