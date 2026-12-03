#!/bin/bash
# Esimerkkipyynnöt koko kirjautumisketjusta. Ajo Git Bashissa: bash esimerkit.sh
# Sovelluksen pitää olla käynnissä (docker compose up) ja tietokannan puhdas.
#
# Kirjautuminen tallentaa salatun evästeen quarkus-credential tiedostoon evasteet.txt,
# ja seuraavat pyynnöt lähettävät sen mukana (-b).

OSOITE=http://localhost:8080
EVASTEET=evasteet.txt
rm -f "$EVASTEET"

# Tulostaa otsikon ja odotetun tuloksen ennen jokaista pyyntöä.
vaihe() {
  echo
  echo "=== $1"
  echo "    Odotettu: $2"
}

# -s: ei edistymispalkkia, -w: tulostaa lopuksi HTTP-tilakoodin
CURL=(curl -s -w "\n--> HTTP %{http_code}\n")

vaihe "1. Kaikki tapahtumat JSONina (ei vaadi kirjautumista)" "200"
"${CURL[@]}" "$OSOITE/api/tapahtumat"

vaihe "2. Kirjautuminen matin tunnuksilla" "302 ja eväste tallentuu"
"${CURL[@]}" -c "$EVASTEET" -o /dev/null \
  -d "j_username=matti&j_password=matti123" "$OSOITE/j_security_check"

vaihe "3. Suojattu pyyntö: ilmoittautuminen Kevätjuhlaan (id 3)" "201"
"${CURL[@]}" -b "$EVASTEET" -X POST "$OSOITE/api/tapahtumat/3/ilmoittautumiset"

vaihe "4. Sama ilmoittautuminen uudestaan" "409 Olet jo ilmoittautunut"
"${CURL[@]}" -b "$EVASTEET" -X POST "$OSOITE/api/tapahtumat/3/ilmoittautumiset"

vaihe "5. Uusi tapahtuma" "201 ja luotu tapahtuma"
"${CURL[@]}" -b "$EVASTEET" -H "Content-Type: application/json" \
  -d '{"otsikko":"Quarkus-ilta","kuvaus":"Demo","alkamisaika":"2027-03-15T18:00:00","enimmaisOsallistujat":10,"tapahtumapaikkaId":1}' \
  "$OSOITE/api/tapahtumat"

vaihe "6. Virheellinen syöte" "400 ja virheelliset kentät"
"${CURL[@]}" -b "$EVASTEET" -H "Content-Type: application/json" \
  -d '{"otsikko":"","alkamisaika":"2020-01-01T10:00:00","enimmaisOsallistujat":0,"tapahtumapaikkaId":1}' \
  "$OSOITE/api/tapahtumat"

vaihe "7. Toisen käyttäjän (maijan) tapahtuman poisto" "403"
"${CURL[@]}" -b "$EVASTEET" -X DELETE "$OSOITE/api/tapahtumat/3"

vaihe "8. Uloskirjautuminen" "303 ja eväste poistetaan"
"${CURL[@]}" -b "$EVASTEET" -c "$EVASTEET" -o /dev/null -X POST "$OSOITE/kirjaudu-ulos"

vaihe "9. Suojattu pyyntö uloskirjautumisen jälkeen" "302 ohjaus kirjautumissivulle"
"${CURL[@]}" -b "$EVASTEET" -o /dev/null -X POST "$OSOITE/api/tapahtumat/3/ilmoittautumiset"
