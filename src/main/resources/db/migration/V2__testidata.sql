-- V2: testidata. Kaikki käyttäjät ovat keksittyjä (CSC:n opiskelijaprojekteissa
-- ei saa käsitellä henkilötietoja).
--
-- Salasanat ovat bcrypt-tiivisteitä, jotka on luotu Quarkusin BcryptUtil.bcryptHash():lla:
--   yllapitaja / yllapitaja123   (YLLAPITAJA)
--   matti      / matti123        (KAYTTAJA)
--   maija      / maija123        (KAYTTAJA)
-- Muoto $2a$10$<22 merkin suola><31 merkin tiiviste>: "10" on kustannuskerroin (2^10 kierrosta).

INSERT INTO kayttajat (kayttajatunnus, salasanan_tiiviste, rooli) VALUES
    ('yllapitaja', '$2a$10$iklw9szijnIzuA/6Lo83g.F2biCpWdt213pl9iVMYz1ug9zJpCFuO', 'YLLAPITAJA'),
    ('matti',      '$2a$10$g.XCFg526nbI.uCoX5Ecw.HZf0W1YcVCXQdPR3vVrwx3Q5e9Qa94W', 'KAYTTAJA'),
    ('maija',      '$2a$10$NcsGD/Ycm14mOTbnBt/61OluSIYtjiX5Og6S91fhCcOWlGaNROOIC', 'KAYTTAJA');

INSERT INTO tapahtumapaikat (nimi, osoite, kapasiteetti) VALUES
    ('Kampussali',          'Opistotie 1, Kuopio',      200),
    ('Pajaluokka',          'Teollisuuskatu 5, Kuopio',  25),
    ('Kirjaston auditorio', 'Kirjastokatu 2, Kuopio',    80);

INSERT INTO tapahtumat (otsikko, kuvaus, alkamisaika, enimmais_osallistujat, tapahtumapaikka_id, jarjestaja_id) VALUES
    ('Quarkus-työpaja', 'Tehdään REST-rajapinta Quarkusilla alusta loppuun.', '2027-01-15 10:00', 20,
        (SELECT id FROM tapahtumapaikat WHERE nimi = 'Pajaluokka'), (SELECT id FROM kayttajat WHERE kayttajatunnus = 'yllapitaja')),
    ('Docker-ilta', 'Konttien perusteet ja sovelluksen vienti CSC Rahtiin.', '2027-01-22 17:00', 60,
        (SELECT id FROM tapahtumapaikat WHERE nimi = 'Kirjaston auditorio'), (SELECT id FROM kayttajat WHERE kayttajatunnus = 'matti')),
    ('Kevätjuhla', 'Opiskelijoiden kevätjuhla.', '2027-05-20 18:00', 150,
        (SELECT id FROM tapahtumapaikat WHERE nimi = 'Kampussali'), (SELECT id FROM kayttajat WHERE kayttajatunnus = 'maija')),
    ('Pienryhmäsparraus', 'Vain kaksi paikkaa, hyvä transaktion testaamiseen.', '2027-02-01 12:00', 2,
        (SELECT id FROM tapahtumapaikat WHERE nimi = 'Pajaluokka'), (SELECT id FROM kayttajat WHERE kayttajatunnus = 'yllapitaja'));

INSERT INTO ilmoittautumiset (kayttaja_id, tapahtuma_id, ilmoittautumisaika) VALUES
    ((SELECT id FROM kayttajat WHERE kayttajatunnus = 'matti'), (SELECT id FROM tapahtumat WHERE otsikko = 'Quarkus-työpaja'), NOW()),
    ((SELECT id FROM kayttajat WHERE kayttajatunnus = 'maija'), (SELECT id FROM tapahtumat WHERE otsikko = 'Quarkus-työpaja'), NOW()),
    ((SELECT id FROM kayttajat WHERE kayttajatunnus = 'matti'), (SELECT id FROM tapahtumat WHERE otsikko = 'Pienryhmäsparraus'), NOW());
