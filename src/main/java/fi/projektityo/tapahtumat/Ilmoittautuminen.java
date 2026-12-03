package fi.projektityo.tapahtumat;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

// Kuka käyttäjä on ilmoittautunut mihinkin tapahtumaan (käyttäjä–tapahtuma-liitostaulu).
@Entity
@Table(name = "ilmoittautumiset")
public class Ilmoittautuminen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    public Kayttaja kayttaja;

    @ManyToOne(fetch = FetchType.LAZY)
    public Tapahtuma tapahtuma;

    public LocalDateTime ilmoittautumisaika;
}
