package fi.projektityo.tapahtumat;

import io.quarkus.security.jpa.Password;
import io.quarkus.security.jpa.PasswordType;
import io.quarkus.security.jpa.Roles;
import io.quarkus.security.jpa.UserDefinition;
import io.quarkus.security.jpa.Username;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// @UserDefinition: kirjautuessa Quarkus etsii käyttäjän tästä taulusta.
// @Username, @Password ja @Roles kertovat, mistä kentästä mikäkin tieto löytyy.
@Entity
@Table(name = "kayttajat")
@UserDefinition
public class Kayttaja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Username
    public String kayttajatunnus;

    @Password(PasswordType.MCF)          // bcrypt-tiiviste, ei selväkielistä salasanaa
    @Column(name = "salasanan_tiiviste")
    public String salasananTiiviste;

    @Roles                               // KAYTTAJA tai YLLAPITAJA
    public String rooli;
}
