# Asettaa tämän projektin Java-ympäristön VAIN nykyiseen PowerShell-ikkunaan.
# Käyttö (projektikansiossa):   . .\dev-env.ps1
# VS Coden terminaalissa tätä ei tarvita, koska .vscode/settings.json hoitaa saman.
# Muut kurssitehtävät (JDK 11) eivät muutu, koska mitään ei tallenneta pysyvästi.

# Vaihda polku oman JDK 21 -asennuksesi kansioon (versionumero vaihtelee koneittain).
$env:JAVA_HOME ="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;C:\Windows\System32\WindowsPowerShell\v1.0;$env:LOCALAPPDATA\Microsoft\WindowsApps;$env:Path"

Write-Host "JAVA_HOME = $env:JAVA_HOME"
java -version
