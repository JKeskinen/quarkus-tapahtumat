package fi.projektityo.tapahtumat;

import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// @QuarkusTest käynnistää sovelluksen ja tyhjän tietokannan, johon Flyway lisää testidatan.
@QuarkusTest
class TapahtumatTest {

    @Inject
    KayttajaRepository kayttajaRepository;

    @Inject
    TapahtumaRepository tapahtumaRepository;

    @Inject
    IlmoittautuminenRepository ilmoittautuminenRepository;

    @Test
    @Transactional
    void testidataOnLadattu() {
        assertEquals(3, kayttajaRepository.count());
        assertEquals(4, tapahtumaRepository.count());
        assertEquals(3, ilmoittautuminenRepository.count());
    }

    @Test
    @Transactional
    void salasanaOnTallennettuTiivisteena() {
        Kayttaja matti = kayttajaRepository.haeTunnuksella("matti");
        assertTrue(BcryptUtil.matches("matti123", matti.salasananTiiviste));
    }

    @Test
    @Transactional
    void tapahtumatHaetaanPaikkoineenAlkamisajanMukaan() {
        List<Tapahtuma> tapahtumat = tapahtumaRepository.listaaKaikki();
        assertEquals("Quarkus-työpaja", tapahtumat.get(0).otsikko);
        assertEquals("Pajaluokka", tapahtumat.get(0).tapahtumapaikka.nimi);
    }

    @Test
    @Transactional
    void ilmoittautuneetLasketaan() {
        Tapahtuma tyopaja = tapahtumaRepository.find("otsikko", "Quarkus-työpaja").firstResult();
        assertEquals(2, ilmoittautuminenRepository.laskeTapahtumalle(tyopaja.id));
    }
}
