{
  description = "Write: handwritten notes (package and dev shell for Linux and Android builds)";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
  # sources of dependencies are git submodules
  inputs.self.submodules = true;

  outputs = { self, nixpkgs }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs {
        inherit system;
        config = {
          allowUnfree = true;
          android_sdk.accept_license = true;
        };
      };

      linuxLibs = with pkgs; [ libx11 libxi libxext libxcursor libxrandr libglvnd curl ];
      # libcurl is loaded at runtime (for HTTPS), so the linker doesn't add it to the rpath by itself
      curlLib = "${pkgs.lib.getLib pkgs.curl}/lib";
      rev = self.shortRev or self.dirtyShortRev or "unknown";
      date = self.lastModifiedDate;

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
      packages.${system}.default = pkgs.stdenv.mkDerivation {
        pname = "write";
        version = "unstable-${builtins.substring 0 8 date}";
        src = self;
        nativeBuildInputs = [ pkgs.pkg-config pkgs.patchelf ];
        buildInputs = linuxLibs;
        # see devShell
        hardeningDisable = [ "fortify" "format" ];
        enableParallelBuilding = true;
        # there's no git repository in the sandbox, so version info is passed in
        makeFlags = [
          "-C" "syncscribble" "DEBUG=0" "AUTOMATION=0"  # as for other packages, no UI automation
          "GIT_REV=${rev}" "GIT_DESCRIBE=${rev}"
          "GIT_DATE=${builtins.substring 0 4 date}-${builtins.substring 4 2 date}-${builtins.substring 6 2 date}"
        ];
        installPhase = ''
          runHook preInstall
          # the app looks for its resources next to the executable
          app=$out/share/write
          install -Dm755 syncscribble/build/Release/Write $app/Write
          install -m644 -t $app scribbleres/fonts/Roboto-Regular.ttf scribbleres/fonts/DroidSansFallback.ttf \
            scribbleres/Intro.svg
          mkdir -p $out/bin
          ln -s $app/Write $out/bin/Write
          install -Dm644 scribbleres/linux/Write144x144.png $out/share/icons/hicolor/144x144/apps/Write.png
          install -Dm644 scribbleres/linux/Write.desktop $out/share/applications/Write.desktop
          substituteInPlace $out/share/applications/Write.desktop \
            --replace-fail /opt/Write/Write $out/bin/Write --replace-fail Icon=Write144x144 Icon=Write
          runHook postInstall
        '';
        postFixup = ''
          patchelf --add-rpath ${curlLib} $out/share/write/Write
        '';
        meta.mainProgram = "Write";
      };

      devShells.${system}.default = pkgs.mkShell {
        packages = with pkgs; [ gnumake pkg-config jdk17 androidSdk ];
        buildInputs = linuxLibs;
        # fortify: warns in -O0 (DEBUG=1) builds; format: Nix adds -Werror=format-security, which upstream code fails
        hardeningDisable = [ "fortify" "format" ];
        shellHook = ''
          export NIX_LDFLAGS="$NIX_LDFLAGS -rpath ${curlLib}"
        '';

        ANDROID_HOME = sdkRoot;
        JAVA_HOME = pkgs.jdk17.home;
        # aapt2 downloaded by Gradle from Maven doesn't run on NixOS
        GRADLE_OPTS = "-Dorg.gradle.project.android.aapt2FromMavenOverride=${sdkRoot}/build-tools/${buildTools}/aapt2";
      };
    };
}
