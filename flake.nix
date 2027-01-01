{
  description = "Thaumation, a NeoForge mod for Minecraft 1.21.1";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-26.11";

  outputs = { nixpkgs, ... }:
    let
      pkgs = import nixpkgs {
        system = "x86_64-linux";
        # The mod has its own licence, which Nix can only call unfree.
        config.allowUnfreePredicate = package: nixpkgs.lib.getName package == "vis-storm";
      };
      vis-storm = pkgs.callPackage ./default.nix { };
    in
    {
      packages.x86_64-linux.default = vis-storm;
      checks.x86_64-linux.default = vis-storm;
      devShells.x86_64-linux.default = vis-storm.devShell;
    };
}
