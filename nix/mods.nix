# The other mods, each fetched from its own publisher by hash. None of them is stored in this
# repository or copied into the Thaumation jar.
{ lib, fetchurl, linkFarm }:
let
  jar = url: hash: fetchurl {
    inherit url hash;
    name = lib.replaceStrings [ "%2B" ] [ "+" ] (baseNameOf url);
  };
  modrinth = path: jar "https://cdn.modrinth.com/data/${path}";

  # Thaumation does not load without these.
  required = {
    thaumaturge = jar "https://mediafilez.forgecdn.net/files/10744/799/thaumaturge-1.21.1-NeoForge-1.2.1.jar"
      "sha256-KsqGkD2bSjZAZC2yOK5YkZGoTgalcKl3F1104YoFe+g=";
    curios = modrinth "vvuO3ImH/versions/8lywiRts/curios-neoforge-9.6.1%2B1.21.1.jar"
      "sha512:da2b98fac6c9c01cddbc37e35392f9ba4ef430b580549297bfbff2f04632d31b63da66f5db281e28bc7828f7a0f31672c0a71008ac8f2f530fe43e78ae0c4bc0";
    lithostitched = modrinth "XaDC71GB/versions/cZu4cHY3/lithostitched-1.8.1-neoforge-21.1.jar"
      "sha512:6c02b8b269269d5aa84cb03bf824a1b5d52838e806c2fec8727eb4049925592dac9bb65c996858751fbb722f22ac59c4be09860e1f01e8f7b97c95be3faf7a57";
  };

  # Thaumation uses this if it is there.
  jei = modrinth "u6dRKJwZ/versions/Eynzc0hl/jei-1.21.1-neoforge-19.76.1.484.jar"
    "sha512:ba1534370217b888f4cec4381139029745ff99339fe8b0a787c10d9aa1544d178fa621766a26b01a4ea6503a249e1a3ae20275de5787aa107dff4ac007d9a9e8";

  # Its sorting buttons would cover the search box: an annotation on the screens moves them.
  inventoryProfilesNext = modrinth "O7RBXm3n/versions/vjuNnHLv/InventoryProfilesNext-neoforge-1.21.1-2.2.5.jar"
    "sha512:521296cc7e4fa48e06eb0c00d430968c7b879946db5b02e632cc724672759ac152e11bd9d320bd09f7418edd6fe4ece521a1a2cac49d7f5687519c69a0bcbf12";

  # Lunar Mind golems run its computers. Without it they are ordinary golems.
  computercraft = modrinth "gu7yAYhd/versions/1fBwB1Up/cc-tweaked-1.21.1-forge-1.123.0.jar"
    "sha512:518f199d80c51f6c9832e1358b4db58bf72854d8af8d7bafb62b3c12d93443f61b9c3774aac0154996ee5f12fb6c5a2e32d7fa28e77c1e8ce3436f9697cbe7b3";

  folder = name: mods: linkFarm name (lib.mapAttrs' (mod: lib.nameValuePair "${mod}.jar") mods);
in
{
  # The ones that the code is compiled against.
  compile = [ required.thaumaturge jei inventoryProfilesNext computercraft ];
  requiredFolder = folder "thaumation-required-mods" required;
  optionalFolder = folder "thaumation-optional-mods" { inherit computercraft; };
}
