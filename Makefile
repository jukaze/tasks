SHELL := /bin/bash
.DEFAULT_GOAL := debug

ROOT_DIR          := $(CURDIR)
BUILD_DIR         := $(ROOT_DIR)/.build
TMP_BASE          := $(BUILD_DIR)/tmp
FAKE_HOME         := $(BUILD_DIR)/user-home
OUT_DIR           := $(BUILD_DIR)/out

JAVA_SRC          := $(ROOT_DIR)/Tarefas.java
MANIFEST          := $(ROOT_DIR)/AndroidManifest.xml

JDK_DIR           := $(BUILD_DIR)/jdk
UNAME_ARCH        := $(shell uname -m)
TEMURIN_ARCH      := $(if $(filter aarch64 arm64,$(UNAME_ARCH)),aarch64,x64)
TEMURIN_URL       := https://api.adoptium.net/v3/binary/latest/17/ga/linux/$(TEMURIN_ARCH)/jdk/hotspot/normal/eclipse

ANDROID_HOME      ?= $(BUILD_DIR)/android-sdk
ANDROID_USER_HOME := $(BUILD_DIR)/android-user-home
CMDLINE_DIR       := $(ANDROID_HOME)/cmdline-tools/latest
CMDLINE_URL       := https://dl.google.com/android/repository/commandlinetools-linux_latest.zip
SDKMANAGER        := $(CMDLINE_DIR)/bin/sdkmanager
ADB               := $(ANDROID_HOME)/platform-tools/adb

COMPILE_SDK       := 35
MIN_SDK           := 26
TARGET_SDK        := 35
VERSION_CODE      := 17
VERSION_NAME      := 4.1.0
BUILD_TOOLS       := 35.0.0

BUILD_TOOLS_DIR   := $(ANDROID_HOME)/build-tools/$(BUILD_TOOLS)
AAPT2             := $(BUILD_TOOLS_DIR)/aapt2
ZIPALIGN          := $(BUILD_TOOLS_DIR)/zipalign
D8_JAR            := $(BUILD_TOOLS_DIR)/lib/d8.jar
APKSIGNER_JAR     := $(BUILD_TOOLS_DIR)/lib/apksigner.jar
ANDROID_JAR       := $(ANDROID_HOME)/platforms/android-$(COMPILE_SDK)/android.jar

MAX_HEAP          := 512m

KEYSTORE          ?= $(BUILD_DIR)/debug.keystore
KEY_ALIAS         ?= androiddebugkey
KEY_PASS          ?= android
STORE_PASS        ?= $(KEY_PASS)
ifeq ($(strip $(KEYSTORE)),)
KEYSTORE          := $(BUILD_DIR)/debug.keystore
endif
ifeq ($(strip $(KEY_ALIAS)),)
KEY_ALIAS         := androiddebugkey
endif
ifeq ($(strip $(KEY_PASS)),)
KEY_PASS          := android
endif
ifeq ($(strip $(STORE_PASS)),)
STORE_PASS        := $(KEY_PASS)
endif
export APKSIGNER_KEY_ALIAS  = $(KEY_ALIAS)
export APKSIGNER_STORE_PASS = $(STORE_PASS)
export APKSIGNER_KEY_PASS   = $(KEY_PASS)

DEBUG_APK         := $(OUT_DIR)/app-debug.apk
RELEASE_APK       := $(OUT_DIR)/app-release.apk

JAVA_HOME_AUTO     = $(shell if [ -x "$(JDK_DIR)/bin/javac" ]; then echo "$(JDK_DIR)"; elif [ -n "$$JAVA_HOME" ] && [ -x "$$JAVA_HOME/bin/javac" ]; then echo "$$JAVA_HOME"; elif command -v javac >/dev/null 2>&1; then dirname $$(dirname $$(readlink -f $$(command -v javac))); fi)

.PHONY: help setup init-dirs install-deps install-jdk install-sdk keystore build debug release install log clean distclean

help: ## Mostra os comandos disponíveis
	@echo "Tarefas Android (Java puro / sem Gradle / .build portátil)"
	@grep -E '^[a-zA-Z_-]+:.*?## ' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-14s\033[0m %s\n", $$1, $$2}'

init-dirs:
	@mkdir -p "$(BUILD_DIR)" "$(TMP_BASE)" "$(FAKE_HOME)/.android" "$(ANDROID_HOME)" "$(ANDROID_USER_HOME)" "$(OUT_DIR)"

setup: init-dirs install-jdk install-sdk keystore ## Configura Temurin JDK 17 portátil e Android SDK 35 em .build/

install-deps: ## Instala utilitários base no Debian 12+ (caso ausentes)
	sudo apt-get update
	sudo apt-get install -y curl unzip zip ca-certificates

install-jdk: init-dirs ## Baixa Eclipse Temurin JDK 17 portátil em .build/jdk
	@if [ ! -x "$(JDK_DIR)/bin/javac" ]; then \
		echo "==> Baixando Eclipse Temurin JDK 17 portátil ($(TEMURIN_ARCH))..."; \
		TMP_TAR=$$(mktemp -p "$(TMP_BASE)" temurin17-XXXXXX.tar.gz); \
		TMP_EXTRACT=$$(mktemp -d -p "$(TMP_BASE)" temurin17-XXXXXX); \
		trap 'rm -rf "$$TMP_TAR" "$$TMP_EXTRACT"' EXIT; \
		curl -fL --retry 3 -o "$$TMP_TAR" "$(TEMURIN_URL)"; \
		tar -xzf "$$TMP_TAR" -C "$$TMP_EXTRACT"; \
		rm -rf "$(JDK_DIR)"; \
		mv "$$TMP_EXTRACT"/jdk-* "$(JDK_DIR)"; \
	fi

install-sdk: init-dirs install-jdk ## Instala Android SDK mínimo + adb em .build/android-sdk
	@if [ ! -x "$(ANDROID_JAR)" ] || [ ! -x "$(AAPT2)" ] || [ ! -x "$(ADB)" ]; then \
		if [ ! -x "$(SDKMANAGER)" ]; then \
			echo "==> Baixando Android Command Line Tools..."; \
			mkdir -p "$(ANDROID_HOME)/cmdline-tools"; \
			TMP_ZIP=$$(mktemp -p "$(TMP_BASE)" cmdline-XXXXXX.zip); \
			TMP_DIR=$$(mktemp -d -p "$(TMP_BASE)" cmdline-XXXXXX); \
			trap 'rm -rf "$$TMP_ZIP" "$$TMP_DIR"' EXIT; \
			curl -fL --retry 3 -o "$$TMP_ZIP" "$(CMDLINE_URL)"; \
			unzip -q -o "$$TMP_ZIP" -d "$$TMP_DIR"; \
			rm -rf "$(CMDLINE_DIR)"; \
			mv "$$TMP_DIR/cmdline-tools" "$(CMDLINE_DIR)"; \
		fi; \
		JAVA_HOME="$(JAVA_HOME_AUTO)"; \
		export JAVA_HOME HOME="$(FAKE_HOME)" TMPDIR="$(TMP_BASE)" ANDROID_HOME="$(ANDROID_HOME)" ANDROID_SDK_ROOT="$(ANDROID_HOME)" ANDROID_USER_HOME="$(ANDROID_USER_HOME)"; \
		yes | "$(SDKMANAGER)" --sdk_root="$(ANDROID_HOME)" --licenses >/dev/null 2>&1 || true; \
		"$(SDKMANAGER)" --sdk_root="$(ANDROID_HOME)" "platform-tools" "platforms;android-$(COMPILE_SDK)" "build-tools;$(BUILD_TOOLS)"; \
	fi

keystore: init-dirs install-jdk ## Gera .build/debug.keystore localmente
	@if [ ! -f "$(KEYSTORE)" ]; then \
		JAVA_HOME="$(JAVA_HOME_AUTO)"; \
		HOME="$(FAKE_HOME)" TMPDIR="$(TMP_BASE)" "$$JAVA_HOME/bin/keytool" \
			-J-Xmx$(MAX_HEAP) -J-Duser.home="$(FAKE_HOME)" \
			-genkeypair -keystore "$(KEYSTORE)" -storepass "$(KEY_PASS)" -keypass "$(KEY_PASS)" \
			-alias "$(KEY_ALIAS)" -keyalg RSA -keysize 2048 -validity 10000 \
			-dname "CN=Tarefas Debug,O=Tarefas,C=BR"; \
	fi

build: debug ## Alias para 'make debug'

define write_res
	@mkdir -p "$(1)/values" "$(1)/drawable" "$(1)/mipmap-anydpi-v26" "$(1)/xml" "$(1)/layout"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<resources>' \
		'    <string name="app_name">Tarefas</string>' \
		'    <string name="widget_today_name">Tarefas · Hoje</string>' \
		'    <string name="widget_today_desc">Lista rápida de tarefas para hoje e progresso diário</string>' \
		'    <string name="widget_scheduled_name">Tarefas · Agendadas</string>' \
		'    <string name="widget_scheduled_desc">Próximas tarefas agendadas com data e horário</string>' \
		'    <style name="Theme.Tarefas" parent="@android:style/Theme.DeviceDefault.NoActionBar">' \
		'        <item name="android:windowBackground">#FF2D2A2E</item>' \
		'        <item name="android:windowNoTitle">true</item>' \
		'        <item name="android:windowActionBar">false</item>' \
		'        <item name="android:statusBarColor">@android:color/transparent</item>' \
		'        <item name="android:navigationBarColor">@android:color/transparent</item>' \
		'    </style>' \
		'</resources>' \
		> "$(1)/values/app.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">' \
		'    <background android:drawable="@drawable/ic_launcher_background" />' \
		'    <foreground android:drawable="@drawable/ic_launcher_foreground" />' \
		'</adaptive-icon>' \
		> "$(1)/mipmap-anydpi-v26/ic_launcher.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<vector xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    xmlns:aapt="http://schemas.android.com/aapt"' \
		'    android:width="108dp"' \
		'    android:height="108dp"' \
		'    android:viewportWidth="108"' \
		'    android:viewportHeight="108">' \
		'    <path android:pathData="M0,0h108v108h-108z">' \
		'        <aapt:attr name="android:fillColor">' \
		'            <gradient android:startX="0" android:startY="0" android:endX="108" android:endY="108" android:type="linear">' \
		'                <item android:offset="0" android:color="#FF2D2A2E" />' \
		'                <item android:offset="1" android:color="#FF19181A" />' \
		'            </gradient>' \
		'        </aapt:attr>' \
		'    </path>' \
		'</vector>' \
		> "$(1)/drawable/ic_launcher_background.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<vector xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    xmlns:aapt="http://schemas.android.com/aapt"' \
		'    android:width="108dp"' \
		'    android:height="108dp"' \
		'    android:viewportWidth="512"' \
		'    android:viewportHeight="512">' \
		'    <path' \
		'        android:pathData="M256,122 A134,134 0 1,1 255.9,122 Z"' \
		'        android:strokeWidth="26"' \
		'        android:fillColor="#00000000">' \
		'        <aapt:attr name="android:strokeColor">' \
		'            <gradient android:startX="122" android:startY="122" android:endX="390" android:endY="390" android:type="linear">' \
		'                <item android:offset="0" android:color="#FFFFD866" />' \
		'                <item android:offset="0.55" android:color="#FFA9DC76" />' \
		'                <item android:offset="1" android:color="#FF78DCE8" />' \
		'            </gradient>' \
		'        </aapt:attr>' \
		'    </path>' \
		'    <path' \
		'        android:pathData="M190,258 L236,304 L328,206"' \
		'        android:strokeWidth="32"' \
		'        android:strokeColor="#FFFCFCFA"' \
		'        android:strokeLineCap="round"' \
		'        android:strokeLineJoin="round"' \
		'        android:fillColor="#00000000" />' \
		'    <path' \
		'        android:fillColor="#FFFF6188"' \
		'        android:pathData="M352,126 A18,18 0 1,1 351.9,126 Z" />' \
		'</vector>' \
		> "$(1)/drawable/ic_launcher_foreground.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<vector xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:width="24dp"' \
		'    android:height="24dp"' \
		'    android:viewportWidth="24"' \
		'    android:viewportHeight="24">' \
		'    <path' \
		'        android:pathData="M12,3.5 A8.5,8.5 0 1,1 11.99,3.5 Z"' \
		'        android:strokeWidth="2.2"' \
		'        android:strokeColor="#FFFFFFFF"' \
		'        android:fillColor="#00000000" />' \
		'    <path' \
		'        android:pathData="M8.2,12.2 L10.8,14.8 L16,9.4"' \
		'        android:strokeWidth="2.2"' \
		'        android:strokeColor="#FFFFFFFF"' \
		'        android:strokeLineCap="round"' \
		'        android:strokeLineJoin="round"' \
		'        android:fillColor="#00000000" />' \
		'</vector>' \
		> "$(1)/drawable/ic_notification.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<full-backup-content>' \
		'    <include domain="sharedpref" path="tarefas_prefs.xml" />' \
		'    <include domain="file" path="tarefas_data.json" />' \
		'</full-backup-content>' \
		> "$(1)/xml/backup_rules.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<data-extraction-rules>' \
		'    <cloud-backup>' \
		'        <include domain="sharedpref" path="tarefas_prefs.xml" />' \
		'        <include domain="file" path="tarefas_data.json" />' \
		'    </cloud-backup>' \
		'    <device-transfer>' \
		'        <include domain="sharedpref" path="tarefas_prefs.xml" />' \
		'        <include domain="file" path="tarefas_data.json" />' \
		'    </device-transfer>' \
		'</data-extraction-rules>' \
		> "$(1)/xml/data_extraction_rules.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FF2D2A2E" />' \
		'    <stroke android:width="1dp" android:color="#21FCFCFA" />' \
		'    <corners android:radius="24dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_bg_dark.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FFFAF8F4" />' \
		'    <stroke android:width="1dp" android:color="#24221F22" />' \
		'    <corners android:radius="24dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_bg_light.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FF221F22" />' \
		'    <corners android:topLeftRadius="24dp" android:topRightRadius="24dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_header_bg_dark.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FFF3F0EA" />' \
		'    <corners android:topLeftRadius="24dp" android:topRightRadius="24dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_header_bg_light.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FF343136" />' \
		'    <stroke android:width="1dp" android:color="#14FCFCFA" />' \
		'    <corners android:radius="16dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_item_bg_dark.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FFFFFFFF" />' \
		'    <stroke android:width="1dp" android:color="#14221F22" />' \
		'    <corners android:radius="16dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_item_bg_light.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FF3B2C32" />' \
		'    <stroke android:width="1dp" android:color="#5CFF6188" />' \
		'    <corners android:radius="16dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_item_overdue_dark.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FFFDF0F3" />' \
		'    <stroke android:width="1dp" android:color="#57CF2F59" />' \
		'    <corners android:radius="16dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_item_overdue_light.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FF3B383D" />' \
		'    <corners android:radius="99dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_pill_dark.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FFEAE5DC" />' \
		'    <corners android:radius="99dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_pill_light.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="oval">' \
		'    <solid android:color="#FFFFD866" />' \
		'</shape>' \
		> "$(1)/drawable/widget_add_btn_dark.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="oval">' \
		'    <solid android:color="#FF2D2A2E" />' \
		'</shape>' \
		> "$(1)/drawable/widget_add_btn_light.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<ripple xmlns:android="http://schemas.android.com/apk/res/android" android:color="#33FFD866">' \
		'    <item android:id="@android:id/mask">' \
		'        <shape android:shape="oval"><solid android:color="#FFFFFFFF" /></shape>' \
		'    </item>' \
		'</ripple>' \
		> "$(1)/drawable/widget_check_ripple.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FFFFFFFF" />' \
		'    <corners android:radius="3dp" />' \
		'</shape>' \
		> "$(1)/drawable/widget_priority_bar.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">' \
		'    <solid android:color="#FFFFFFFF" />' \
		'</shape>' \
		> "$(1)/drawable/widget_solid_white.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<vector xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">' \
		'    <path android:pathData="M12,8 A4,4 0 1,1 11.99,8 Z" android:strokeWidth="2" android:strokeColor="#FFFFFFFF" android:fillColor="#00000000" />' \
		'    <path android:pathData="M12,2.5L12,4.8 M12,19.2L12,21.5 M2.5,12L4.8,12 M19.2,12L21.5,12 M5.3,5.3L6.9,6.9 M17.1,17.1L18.7,18.7 M18.7,5.3L17.1,6.9 M6.9,17.1L5.3,18.7" android:strokeWidth="2" android:strokeColor="#FFFFFFFF" android:strokeLineCap="round" />' \
		'</vector>' \
		> "$(1)/drawable/ic_widget_sun.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<vector xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">' \
		'    <path android:pathData="M5.5,4 L18.5,4 A2.5,2.5 0 0,1 21,6.5 L21,18.5 A2.5,2.5 0 0,1 18.5,21 L5.5,21 A2.5,2.5 0 0,1 3,18.5 L3,6.5 A2.5,2.5 0 0,1 5.5,4 Z" android:strokeWidth="2" android:strokeColor="#FFFFFFFF" android:strokeLineJoin="round" android:fillColor="#00000000" />' \
		'    <path android:pathData="M16,2 L16,6 M8,2 L8,6 M3,9.5 L21,9.5" android:strokeWidth="2" android:strokeColor="#FFFFFFFF" android:strokeLineCap="round" />' \
		'</vector>' \
		> "$(1)/drawable/ic_widget_calendar.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<vector xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">' \
		'    <path android:pathData="M12,5 L12,19 M5,12 L19,12" android:strokeWidth="2.4" android:strokeColor="#FFFFFFFF" android:strokeLineCap="round" />' \
		'</vector>' \
		> "$(1)/drawable/ic_widget_plus.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<vector xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">' \
		'    <path android:pathData="M12,3.5 A8.5,8.5 0 1,1 11.99,3.5 Z" android:strokeWidth="2.1" android:strokeColor="#FFFFFFFF" android:fillColor="#00000000" />' \
		'</vector>' \
		> "$(1)/drawable/ic_widget_check_ring.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:id="@+id/widget_root"' \
		'    android:layout_width="match_parent"' \
		'    android:layout_height="match_parent"' \
		'    android:orientation="vertical"' \
		'    android:background="@drawable/widget_bg_dark"' \
		'    android:clipToOutline="true">' \
		'    <LinearLayout' \
		'        android:id="@+id/widget_header"' \
		'        android:layout_width="match_parent"' \
		'        android:layout_height="wrap_content"' \
		'        android:orientation="horizontal"' \
		'        android:gravity="center_vertical"' \
		'        android:paddingStart="16dp"' \
		'        android:paddingEnd="12dp"' \
		'        android:paddingTop="12dp"' \
		'        android:paddingBottom="10dp"' \
		'        android:background="@drawable/widget_header_bg_dark">' \
		'        <ImageView' \
		'            android:id="@+id/widget_header_icon"' \
		'            android:layout_width="20dp"' \
		'            android:layout_height="20dp"' \
		'            android:src="@drawable/ic_widget_sun"' \
		'            android:contentDescription="@null" />' \
		'        <LinearLayout' \
		'            android:layout_width="0dp"' \
		'            android:layout_height="wrap_content"' \
		'            android:layout_weight="1"' \
		'            android:orientation="vertical"' \
		'            android:paddingStart="10dp"' \
		'            android:paddingEnd="8dp">' \
		'            <TextView' \
		'                android:id="@+id/widget_title"' \
		'                android:layout_width="wrap_content"' \
		'                android:layout_height="wrap_content"' \
		'                android:text="Hoje"' \
		'                android:textSize="16sp"' \
		'                android:textStyle="bold"' \
		'                android:textColor="#FFFCFCFA"' \
		'                android:maxLines="1"' \
		'                android:ellipsize="end" />' \
		'            <TextView' \
		'                android:id="@+id/widget_subtitle"' \
		'                android:layout_width="wrap_content"' \
		'                android:layout_height="wrap_content"' \
		'                android:text=""' \
		'                android:textSize="11.5sp"' \
		'                android:textColor="#FF9A9899"' \
		'                android:maxLines="1"' \
		'                android:ellipsize="end" />' \
		'        </LinearLayout>' \
		'        <TextView' \
		'            android:id="@+id/widget_count_pill"' \
		'            android:layout_width="wrap_content"' \
		'            android:layout_height="wrap_content"' \
		'            android:text="0"' \
		'            android:textSize="12sp"' \
		'            android:textStyle="bold"' \
		'            android:textColor="#FFFFD866"' \
		'            android:paddingStart="9dp"' \
		'            android:paddingEnd="9dp"' \
		'            android:paddingTop="3dp"' \
		'            android:paddingBottom="3dp"' \
		'            android:layout_marginEnd="8dp"' \
		'            android:background="@drawable/widget_pill_dark" />' \
		'        <ImageView' \
		'            android:id="@+id/widget_add_btn"' \
		'            android:layout_width="32dp"' \
		'            android:layout_height="32dp"' \
		'            android:padding="7dp"' \
		'            android:src="@drawable/ic_widget_plus"' \
		'            android:background="@drawable/widget_add_btn_dark"' \
		'            android:contentDescription="Adicionar" />' \
		'    </LinearLayout>' \
		'    <ImageView' \
		'        android:id="@+id/widget_header_divider"' \
		'        android:layout_width="match_parent"' \
		'        android:layout_height="1dp"' \
		'        android:src="@drawable/widget_solid_white"' \
		'        android:scaleType="fitXY"' \
		'        android:contentDescription="@null" />' \
		'    <FrameLayout' \
		'        android:layout_width="match_parent"' \
		'        android:layout_height="0dp"' \
		'        android:layout_weight="1"' \
		'        android:paddingStart="10dp"' \
		'        android:paddingEnd="10dp"' \
		'        android:paddingTop="8dp"' \
		'        android:paddingBottom="8dp">' \
		'        <ListView' \
		'            android:id="@+id/widget_list"' \
		'            android:layout_width="match_parent"' \
		'            android:layout_height="match_parent"' \
		'            android:divider="@android:color/transparent"' \
		'            android:dividerHeight="6dp"' \
		'            android:scrollbars="none"' \
		'            android:clipToPadding="false"' \
		'            android:paddingBottom="2dp" />' \
		'        <LinearLayout' \
		'            android:id="@+id/widget_empty_view"' \
		'            android:layout_width="match_parent"' \
		'            android:layout_height="match_parent"' \
		'            android:orientation="vertical"' \
		'            android:gravity="center"' \
		'            android:padding="14dp"' \
		'            android:visibility="gone">' \
		'            <ImageView' \
		'                android:id="@+id/widget_empty_icon"' \
		'                android:layout_width="26dp"' \
		'                android:layout_height="26dp"' \
		'                android:src="@drawable/ic_notification"' \
		'                android:layout_marginBottom="6dp"' \
		'                android:contentDescription="@null" />' \
		'            <TextView' \
		'                android:id="@+id/widget_empty_title"' \
		'                android:layout_width="wrap_content"' \
		'                android:layout_height="wrap_content"' \
		'                android:text="Nenhuma tarefa"' \
		'                android:textSize="13.5sp"' \
		'                android:textStyle="bold"' \
		'                android:gravity="center"' \
		'                android:textColor="#FFFCFCFA" />' \
		'            <TextView' \
		'                android:id="@+id/widget_empty_sub"' \
		'                android:layout_width="wrap_content"' \
		'                android:layout_height="wrap_content"' \
		'                android:layout_marginTop="2dp"' \
		'                android:text="Toque no + para criar"' \
		'                android:textSize="11.5sp"' \
		'                android:gravity="center"' \
		'                android:textColor="#FF9A9899" />' \
		'        </LinearLayout>' \
		'    </FrameLayout>' \
		'</LinearLayout>' \
		> "$(1)/layout/widget_tasks.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:id="@+id/widget_item_root"' \
		'    android:layout_width="match_parent"' \
		'    android:layout_height="wrap_content"' \
		'    android:orientation="horizontal"' \
		'    android:gravity="center_vertical"' \
		'    android:paddingStart="10dp"' \
		'    android:paddingEnd="12dp"' \
		'    android:paddingTop="8dp"' \
		'    android:paddingBottom="8dp"' \
		'    android:background="@drawable/widget_item_bg_dark">' \
		'    <ImageView' \
		'        android:id="@+id/widget_item_prio_bar"' \
		'        android:layout_width="3dp"' \
		'        android:layout_height="24dp"' \
		'        android:layout_marginEnd="6dp"' \
		'        android:src="@drawable/widget_priority_bar"' \
		'        android:scaleType="fitXY"' \
		'        android:contentDescription="@null" />' \
		'    <FrameLayout' \
		'        android:id="@+id/widget_item_check_box"' \
		'        android:layout_width="32dp"' \
		'        android:layout_height="32dp"' \
		'        android:layout_marginEnd="4dp"' \
		'        android:background="@drawable/widget_check_ripple">' \
		'        <ImageView' \
		'            android:id="@+id/widget_item_check_icon"' \
		'            android:layout_width="20dp"' \
		'            android:layout_height="20dp"' \
		'            android:layout_gravity="center"' \
		'            android:src="@drawable/ic_widget_check_ring"' \
		'            android:contentDescription="Concluir" />' \
		'    </FrameLayout>' \
		'    <LinearLayout' \
		'        android:id="@+id/widget_item_body"' \
		'        android:layout_width="0dp"' \
		'        android:layout_height="wrap_content"' \
		'        android:layout_weight="1"' \
		'        android:orientation="vertical"' \
		'        android:paddingStart="2dp">' \
		'        <TextView' \
		'            android:id="@+id/widget_item_title"' \
		'            android:layout_width="match_parent"' \
		'            android:layout_height="wrap_content"' \
		'            android:textSize="13.5sp"' \
		'            android:textStyle="bold"' \
		'            android:textColor="#FFFCFCFA"' \
		'            android:maxLines="2"' \
		'            android:ellipsize="end" />' \
		'        <TextView' \
		'            android:id="@+id/widget_item_meta"' \
		'            android:layout_width="match_parent"' \
		'            android:layout_height="wrap_content"' \
		'            android:layout_marginTop="2dp"' \
		'            android:textSize="11.5sp"' \
		'            android:textColor="#FF9A9899"' \
		'            android:maxLines="1"' \
		'            android:ellipsize="end" />' \
		'    </LinearLayout>' \
		'</LinearLayout>' \
		> "$(1)/layout/widget_task_item.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:layout_width="match_parent"' \
		'    android:layout_height="match_parent"' \
		'    android:orientation="vertical"' \
		'    android:background="@drawable/widget_bg_dark">' \
		'    <LinearLayout' \
		'        android:layout_width="match_parent"' \
		'        android:layout_height="wrap_content"' \
		'        android:orientation="horizontal"' \
		'        android:gravity="center_vertical"' \
		'        android:paddingStart="16dp"' \
		'        android:paddingEnd="12dp"' \
		'        android:paddingTop="12dp"' \
		'        android:paddingBottom="10dp"' \
		'        android:background="@drawable/widget_header_bg_dark">' \
		'        <ImageView android:layout_width="20dp" android:layout_height="20dp" android:src="@drawable/ic_widget_sun" android:tint="#FFFFD866" android:contentDescription="@null" />' \
		'        <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical" android:paddingStart="10dp">' \
		'            <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Hoje" android:textSize="16sp" android:textStyle="bold" android:textColor="#FFFCFCFA" />' \
		'            <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="2/4 concluídas" android:textSize="11.5sp" android:textColor="#FFA9DC76" />' \
		'        </LinearLayout>' \
		'        <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="2" android:textSize="12sp" android:textStyle="bold" android:textColor="#FFFFD866" android:paddingStart="9dp" android:paddingEnd="9dp" android:paddingTop="3dp" android:paddingBottom="3dp" android:layout_marginEnd="8dp" android:background="@drawable/widget_pill_dark" />' \
		'        <ImageView android:layout_width="32dp" android:layout_height="32dp" android:padding="7dp" android:src="@drawable/ic_widget_plus" android:tint="#FF1E1C1F" android:background="@drawable/widget_add_btn_dark" android:contentDescription="@null" />' \
		'    </LinearLayout>' \
		'    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="vertical" android:padding="10dp">' \
		'        <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal" android:gravity="center_vertical" android:padding="10dp" android:layout_marginBottom="6dp" android:background="@drawable/widget_item_bg_dark">' \
		'            <ImageView android:layout_width="3dp" android:layout_height="22dp" android:layout_marginEnd="8dp" android:src="@drawable/widget_priority_bar" android:tint="#FFFF6188" android:contentDescription="@null" />' \
		'            <ImageView android:layout_width="18dp" android:layout_height="18dp" android:layout_marginEnd="8dp" android:src="@drawable/ic_widget_check_ring" android:tint="#FFFF6188" android:contentDescription="@null" />' \
		'            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical">' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Revisar relatório trimestral" android:textSize="13sp" android:textStyle="bold" android:textColor="#FFFCFCFA" />' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Hoje · 14:00  #trabalho" android:textSize="11sp" android:textColor="#FFFFD866" />' \
		'            </LinearLayout>' \
		'        </LinearLayout>' \
		'        <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal" android:gravity="center_vertical" android:padding="10dp" android:background="@drawable/widget_item_bg_dark">' \
		'            <ImageView android:layout_width="3dp" android:layout_height="22dp" android:layout_marginEnd="8dp" android:src="@drawable/widget_priority_bar" android:tint="#FFA9DC76" android:contentDescription="@null" />' \
		'            <ImageView android:layout_width="18dp" android:layout_height="18dp" android:layout_marginEnd="8dp" android:src="@drawable/ic_widget_check_ring" android:tint="#FFA9DC76" android:contentDescription="@null" />' \
		'            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical">' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Comprar café e frutas" android:textSize="13sp" android:textStyle="bold" android:textColor="#FFFCFCFA" />' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Hoje · 18:30  #casa" android:textSize="11sp" android:textColor="#FF9A9899" />' \
		'            </LinearLayout>' \
		'        </LinearLayout>' \
		'    </LinearLayout>' \
		'</LinearLayout>' \
		> "$(1)/layout/widget_preview_today.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:layout_width="match_parent"' \
		'    android:layout_height="match_parent"' \
		'    android:orientation="vertical"' \
		'    android:background="@drawable/widget_bg_dark">' \
		'    <LinearLayout' \
		'        android:layout_width="match_parent"' \
		'        android:layout_height="wrap_content"' \
		'        android:orientation="horizontal"' \
		'        android:gravity="center_vertical"' \
		'        android:paddingStart="16dp"' \
		'        android:paddingEnd="12dp"' \
		'        android:paddingTop="12dp"' \
		'        android:paddingBottom="10dp"' \
		'        android:background="@drawable/widget_header_bg_dark">' \
		'        <ImageView android:layout_width="20dp" android:layout_height="20dp" android:src="@drawable/ic_widget_calendar" android:tint="#FF78DCE8" android:contentDescription="@null" />' \
		'        <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical" android:paddingStart="10dp">' \
		'            <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Agendadas" android:textSize="16sp" android:textStyle="bold" android:textColor="#FFFCFCFA" />' \
		'            <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Próximas tarefas com data" android:textSize="11.5sp" android:textColor="#FF9A9899" />' \
		'        </LinearLayout>' \
		'        <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="3" android:textSize="12sp" android:textStyle="bold" android:textColor="#FF78DCE8" android:paddingStart="9dp" android:paddingEnd="9dp" android:paddingTop="3dp" android:paddingBottom="3dp" android:layout_marginEnd="8dp" android:background="@drawable/widget_pill_dark" />' \
		'        <ImageView android:layout_width="32dp" android:layout_height="32dp" android:padding="7dp" android:src="@drawable/ic_widget_plus" android:tint="#FF1E1C1F" android:background="@drawable/widget_add_btn_dark" android:contentDescription="@null" />' \
		'    </LinearLayout>' \
		'    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="vertical" android:padding="10dp">' \
		'        <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal" android:gravity="center_vertical" android:padding="10dp" android:layout_marginBottom="6dp" android:background="@drawable/widget_item_bg_dark">' \
		'            <ImageView android:layout_width="3dp" android:layout_height="22dp" android:layout_marginEnd="8dp" android:src="@drawable/widget_priority_bar" android:tint="#FFFC9867" android:contentDescription="@null" />' \
		'            <ImageView android:layout_width="18dp" android:layout_height="18dp" android:layout_marginEnd="8dp" android:src="@drawable/ic_widget_check_ring" android:tint="#FFFC9867" android:contentDescription="@null" />' \
		'            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical">' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Consulta médica" android:textSize="13sp" android:textStyle="bold" android:textColor="#FFFCFCFA" />' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Amanhã · 10:30  #saúde" android:textSize="11sp" android:textColor="#FF78DCE8" />' \
		'            </LinearLayout>' \
		'        </LinearLayout>' \
		'        <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal" android:gravity="center_vertical" android:padding="10dp" android:background="@drawable/widget_item_bg_dark">' \
		'            <ImageView android:layout_width="3dp" android:layout_height="22dp" android:layout_marginEnd="8dp" android:src="@drawable/widget_priority_bar" android:tint="#FFA9DC76" android:contentDescription="@null" />' \
		'            <ImageView android:layout_width="18dp" android:layout_height="18dp" android:layout_marginEnd="8dp" android:src="@drawable/ic_widget_check_ring" android:tint="#FFA9DC76" android:contentDescription="@null" />' \
		'            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical">' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Pagar fatura do cartão" android:textSize="13sp" android:textStyle="bold" android:textColor="#FFFCFCFA" />' \
		'                <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="5 jan · ↻ Mensal" android:textSize="11sp" android:textColor="#FF78DCE8" />' \
		'            </LinearLayout>' \
		'        </LinearLayout>' \
		'    </LinearLayout>' \
		'</LinearLayout>' \
		> "$(1)/layout/widget_preview_scheduled.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:description="@string/widget_today_desc"' \
		'    android:initialLayout="@layout/widget_tasks"' \
		'    android:maxResizeWidth="600dp"' \
		'    android:maxResizeHeight="800dp"' \
		'    android:minHeight="110dp"' \
		'    android:minResizeHeight="110dp"' \
		'    android:minResizeWidth="180dp"' \
		'    android:minWidth="250dp"' \
		'    android:previewImage="@drawable/ic_launcher_foreground"' \
		'    android:previewLayout="@layout/widget_preview_today"' \
		'    android:resizeMode="horizontal|vertical"' \
		'    android:targetCellHeight="3"' \
		'    android:targetCellWidth="4"' \
		'    android:updatePeriodMillis="1800000"' \
		'    android:widgetCategory="home_screen" />' \
		> "$(1)/xml/widget_today_info.xml"
	@printf '%s\n' \
		'<?xml version="1.0" encoding="utf-8"?>' \
		'<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"' \
		'    android:description="@string/widget_scheduled_desc"' \
		'    android:initialLayout="@layout/widget_tasks"' \
		'    android:maxResizeWidth="600dp"' \
		'    android:maxResizeHeight="800dp"' \
		'    android:minHeight="110dp"' \
		'    android:minResizeHeight="110dp"' \
		'    android:minResizeWidth="180dp"' \
		'    android:minWidth="250dp"' \
		'    android:previewImage="@drawable/ic_launcher_foreground"' \
		'    android:previewLayout="@layout/widget_preview_scheduled"' \
		'    android:resizeMode="horizontal|vertical"' \
		'    android:targetCellHeight="3"' \
		'    android:targetCellWidth="4"' \
		'    android:updatePeriodMillis="1800000"' \
		'    android:widgetCategory="home_screen" />' \
		> "$(1)/xml/widget_scheduled_info.xml"
endef

define run_apk_pipeline
	$(call write_res,$(OUT_DIR)/$(1)/res)
	@set -euo pipefail; \
	JAVA_HOME="$(JAVA_HOME_AUTO)"; \
	export HOME="$(FAKE_HOME)" TMPDIR="$(TMP_BASE)" ANDROID_USER_HOME="$(ANDROID_USER_HOME)"; \
	WORK="$(OUT_DIR)/$(1)"; \
	mkdir -p "$$WORK/gen" "$$WORK/classes" "$$WORK/dex"; \
	"$(AAPT2)" compile --dir "$$WORK/res" -o "$$WORK/compiled_res.zip"; \
	"$(AAPT2)" link -o "$$WORK/base.apk" -I "$(ANDROID_JAR)" --manifest "$(MANIFEST)" \
		--java "$$WORK/gen" --min-sdk-version "$(MIN_SDK)" --target-sdk-version "$(TARGET_SDK)" \
		--version-code "$(VERSION_CODE)" --version-name "$(VERSION_NAME)" --auto-add-overlay \
		$(3) "$$WORK/compiled_res.zip"; \
	find "$$WORK/gen" -name '*.java' > "$$WORK/sources.txt"; \
	echo "$(JAVA_SRC)" >> "$$WORK/sources.txt"; \
	"$$JAVA_HOME/bin/javac" -J-Xmx$(MAX_HEAP) -J-Djava.io.tmpdir="$(TMP_BASE)" \
		-encoding UTF-8 --release 17 -cp "$(ANDROID_JAR)" -d "$$WORK/classes" @"$$WORK/sources.txt"; \
	"$$JAVA_HOME/bin/jar" -J-Xmx128m cf "$$WORK/classes.jar" -C "$$WORK/classes" .; \
	"$$JAVA_HOME/bin/java" -Xmx$(MAX_HEAP) -Djava.io.tmpdir="$(TMP_BASE)" \
		-cp "$(D8_JAR)" com.android.tools.r8.D8 --min-api "$(MIN_SDK)" $(4) \
		--lib "$(ANDROID_JAR)" --output "$$WORK/dex" "$$WORK/classes.jar"; \
	cp "$$WORK/base.apk" "$$WORK/unaligned.apk"; \
	if command -v zip >/dev/null 2>&1; then \
		(cd "$$WORK/dex" && zip -q -j -u "$$WORK/unaligned.apk" classes*.dex); \
	else \
		python3 -c 'import glob, os, sys, zipfile; apk = sys.argv[1]; dex_dir = sys.argv[2]; z = zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED); [z.write(p, os.path.basename(p)) for p in sorted(glob.glob(os.path.join(dex_dir, "classes*.dex")))]; z.close()' "$$WORK/unaligned.apk" "$$WORK/dex"; \
	fi; \
	"$(ZIPALIGN)" -f -p 4 "$$WORK/unaligned.apk" "$$WORK/aligned.apk"; \
	"$$JAVA_HOME/bin/java" -Xmx$(MAX_HEAP) -Djava.io.tmpdir="$(TMP_BASE)" -Duser.home="$(FAKE_HOME)" \
		-jar "$(APKSIGNER_JAR)" sign --ks "$(KEYSTORE)" --ks-key-alias "$$APKSIGNER_KEY_ALIAS" \
		--ks-pass "env:APKSIGNER_STORE_PASS" --key-pass "env:APKSIGNER_KEY_PASS" --out "$(2)" "$$WORK/aligned.apk"; \
	"$$JAVA_HOME/bin/java" -Xmx$(MAX_HEAP) -jar "$(APKSIGNER_JAR)" verify "$(2)"; \
	echo "==> APK ($(1)) pronto em: $(2)"
endef

debug: init-dirs install-jdk install-sdk keystore ## Compila APK Debug
	$(call run_apk_pipeline,debug,$(DEBUG_APK),--debug-mode,--debug)

release: init-dirs install-jdk install-sdk keystore ## Compila APK Release
	$(call run_apk_pipeline,release,$(RELEASE_APK),,--release)

install: debug ## Instala via adb
	HOME="$(FAKE_HOME)" ANDROID_USER_HOME="$(ANDROID_USER_HOME)" "$(ADB)" install -r "$(DEBUG_APK)"

log: install-sdk ## Exibe logcat filtrado do app
	HOME="$(FAKE_HOME)" ANDROID_USER_HOME="$(ANDROID_USER_HOME)" "$(ADB)" logcat -v time | grep -i "app.tarefas"

clean: ## Limpa saídas de compilação
	@rm -rf "$(OUT_DIR)" "$(TMP_BASE)"

distclean: clean ## Remove .build/ inteiro
	@rm -rf "$(BUILD_DIR)"
