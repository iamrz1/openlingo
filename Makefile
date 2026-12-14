.DEFAULT_GOAL := help
.PHONY: help build test screenshots install run logcat clean

GRADLE := ./gradlew
APP_ID := dev.openlingo.app

## help: Show this list of targets.
help:
	@grep -E '^## ' $(MAKEFILE_LIST) | sed 's/^## /  /'

## build: Build the debug APK.
build:
	$(GRADLE) :androidApp:assembleDebug

## test: Run the unit tests of the shared module and the app.
test:
	$(GRADLE) :shared:testDebugUnitTest :androidApp:testDebugUnitTest

## screenshots: Render the main screens to androidApp/src/test/snapshots/images.
screenshots:
	$(GRADLE) -Pscreenshots :androidApp:recordPaparazziDebug

## install: Install the debug APK on a connected device or emulator.
install:
	$(GRADLE) :androidApp:installDebug

## run: Install and launch the app on a connected device or emulator.
run: install
	adb shell am start -n $(APP_ID)/.MainActivity

## logcat: Stream Android logs for the running app.
logcat:
	adb logcat --pid="$$(adb shell pidof -s $(APP_ID))"

## clean: Remove build artifacts.
clean:
	$(GRADLE) clean
