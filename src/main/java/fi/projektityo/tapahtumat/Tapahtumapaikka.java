package fi.projektityo.tapahtumat;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tapahtumapaikat")
public class Tapahtumapaikka {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String nimi;
    public String osoite;
    public int kapasiteetti;
}
