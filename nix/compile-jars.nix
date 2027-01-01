# The libraries the mod compiles against, each fetched from its own publisher.
# Minecraft's own classes come from ../stubs: signatures only, because the
# real jars must not be redistributed through a binary cache.
# `gradle stubs` in the dev shell rewrites them.
{ lib, fetchurl }:
let
  from = maven: lib.mapAttrsToList (path: hash: fetchurl {
    url = "${maven}/${path}";
    inherit hash;
  });
in
from "https://maven.neoforged.net/releases" {
  "net/neoforged/neoforge/21.1.269/neoforge-21.1.269-universal.jar" =
    "sha256-p0FLilDDxokKIXlAEKIVSvFdb4nqspKnnylmzoxBjHU=";
  "net/neoforged/fancymodloader/loader/4.0.46/loader-4.0.46.jar" =
    "sha256-Gvw3IDSkrgGdHDrRjj3KLDs0Zn/Pac9+TlYrmshv8Tk=";
  "net/neoforged/mergetool/2.0.0/mergetool-2.0.0-api.jar" =
    "sha256-AmCIEpTYshiv49Zz8ITTdFpVwos1IF0H1eYtfyIgKgA=";
  "net/fabricmc/sponge-mixin/0.16.4+mixin.0.8.7/sponge-mixin-0.16.4+mixin.0.8.7.jar" =
    "sha256-khosoGbYLRXSk579XrInVOMI23Sx5CdxMKdmJcNjjf0=";
  "org/ow2/asm/asm/9.10.1/asm-9.10.1.jar" =
    "sha256-7YJdEKsTmcjAy2aeaIzwyMgmKbTIOZtYNSto6SyhD8s=";
  "org/ow2/asm/asm-tree/9.10.1/asm-tree-9.10.1.jar" =
    "sha256-PfsNW2oQbNQLWyUOOZNfvy+Sf0R3VGpTaaOsYJzwUGs=";
  "net/neoforged/bus/8.0.5/bus-8.0.5.jar" =
    "sha256-cF4k83dSgJSZpc0MfdMeqr89kzxdOyBgFo6U6e9iWTo=";
} ++ from "https://libraries.minecraft.net" {
  "com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar" =
    "sha256-dmrSoHg/JoeWLIrXTO7MOKKLn3Ki0IXuQ4t4E+ko0Mc=";
  "com/google/code/gson/gson/2.10.1/gson-2.10.1.jar" =
    "sha256-QkHBSncnw0/uplB+yAExij1KkPBw5FJWgQefuU7kxZM=";
  "com/google/guava/guava/32.1.2-jre/guava-32.1.2-jre.jar" =
    "sha256-vGXep8/Z5NrPhBnYrw50FlWFfSeIW7NdlD1xh/w6j84=";
  "com/mojang/authlib/6.0.55/authlib-6.0.55.jar" =
    "sha256-x2drF2bgblf4KEo7x/EUl2uN+7RnvVn7uURCA8BFqG8=";
  "com/mojang/brigadier/1.3.10/brigadier-1.3.10.jar" =
    "sha256-yO5BNuR0rHcjyitDLsjRoryI730exXwxS6njPNyD3XU=";
  "com/mojang/datafixerupper/8.0.16/datafixerupper-8.0.16.jar" =
    "sha256-/8E4vCWWwpF4Gw1eIRzKxR8PI0Xyf8J0LzNc7ffihw0=";
  "io/netty/netty-buffer/4.1.97.Final/netty-buffer-4.1.97.Final.jar" =
    "sha256-pDk/WzlUhsx00DJcm0ExGruVE7oP1++M9G6TRcO/++o=";
  "io/netty/netty-common/4.1.97.Final/netty-common-4.1.97.Final.jar" =
    "sha256-qKygyOk0esx1yIXsx0kZXZd1NpqlILknby0RKCEKbBc=";
  "io/netty/netty-transport/4.1.97.Final/netty-transport-4.1.97.Final.jar" =
    "sha256-GX/S1sa0r+Z32elb8uNrSaC8q9/OBYNoP7c/KaP1pAc=";
  "it/unimi/dsi/fastutil/8.5.12/fastutil-8.5.12.jar" =
    "sha256-tVQ+4I0GLVUc8KXJvA+3BYiwOCB5ApukiUH6nJvopdQ=";
  "org/apache/commons/commons-lang3/3.14.0/commons-lang3-3.14.0.jar" =
    "sha256-e5a/PuaJSau1vEZVWawnDgVRWW+jRSP934kOxBjd4Tw=";
  "org/apache/logging/log4j/log4j-api/2.22.1/log4j-api-2.22.1.jar" =
    "sha256-XXvq5/8V2FFtZRcSHX8Sp5pqwYDfZLX87FXVviEFblM=";
  "org/joml/joml/1.10.5/joml-1.10.5.jar" =
    "sha256-ysnyL4OnqjPuvac8Fv9SYePLSRG2uvz0x56khgmdDJo=";
  "org/lwjgl/lwjgl-opengl/3.3.3/lwjgl-opengl-3.3.3.jar" =
    "sha256-UGLadQ5ffsieJ+i2e31A+oxLFokBWeNfgoEWzmyOyh4=";
  "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar" =
    "sha256-3Jx7LUjoOW1oiV+JAv+gHkYlPeRN/pJ1M/8JRX6/7sQ=";
  "org/slf4j/slf4j-api/2.0.9/slf4j-api-2.0.9.jar" =
    "sha256-CBiTDcjX3rtAMgRhFpHaWOSdQsULb/z9zgLa23w8K2w=";
}
