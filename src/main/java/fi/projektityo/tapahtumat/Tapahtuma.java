package fi.projektityo.tapahtumat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

// Kentät ovat public, joten gettereitä ja settereitä ei tarvita (vrt. Lombokin @Data).
@Entity
@Table(name = "tapahtumat")
public class Tapahtuma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String otsikko;
    public String kuvaus;
    public LocalDateTime alkamisaika;

    @Column(name = "enimmais_osallistujat")
    public int enimmaisOsallistujat;

    // LAZY: paikkaa ja järjestäjää ei haeta automaattisesti.
    // TapahtumaRepository hakee ne "join fetch" -kyselyllä, jottei synny N+1-ongelmaa.
    @ManyToOne(fetch = FetchType.LAZY)
    public Tapahtumapaikka tapahtumapaikka;

    @ManyToOne(fetch = FetchType.LAZY)
    public Kayttaja jarjestaja;
}
