{
  description = "Write dev shell (Linux and Android builds)";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { nixpkgs, ... }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs {
        inherit system;
        config = {
          allowUnfree = true;
          android_sdk.accept_license = true;
        };
      };

      # keep in sync w/ syncscribble/android/app/build.gradle
      buildTools = "34.0.0";
      ndk = "27.3.13750724";
      androidSdk = (pkgs.androidenv.composeAndroidPackages {
        platformVersions = [ "34" ];
        buildToolsVersions = [ buildTools ];
        includeNDK = true;
        ndkVersions = [ ndk ];
      }).androidsdk;
      sdkRoot = "${androidSdk}/libexec/android-sdk";
    in {
      devShells.${system}.default = pkgs.mkShell {
        packages = with pkgs; [ gnumake pkg-config jdk17 androidSdk ];
        buildInputs = with pkgs; [
          libx11 libxi libxext libxcursor libxrandr libglvnd curl
        ];
        # fortify: warns in -O0 (DEBUG=1) builds; format: Nix adds -Werror=format-security, which upstream code fails
        hardeningDisable = [ "fortify" "format" ];

        ANDROID_HOME = sdkRoot;
        JAVA_HOME = pkgs.jdk17.home;
        # aapt2 downloaded by Gradle from Maven doesn't run on NixOS
        GRADLE_OPTS = "-Dorg.gradle.project.android.aapt2FromMavenOverride=${sdkRoot}/build-tools/${buildTools}/aapt2";
      };
    };
}
