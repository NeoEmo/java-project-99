.PHONY: setup start keys delete-keys regenerate-keys run-dev run-dev-win lint lint-win

create-all-txt-java:
	find . -type f -name "*.java" -exec cat {} + > all_code.txt

# Генерация локальной RSA-пары в .secrets
keys:
	mkdir -p .secrets
	if [ ! -s .secrets/jwt_private_key ] || [ ! -s .secrets/jwt_public_key ]; then \
		if [ -s .secrets/jwt_private_key ] || [ -s .secrets/jwt_public_key ]; then \
			echo "Only one RSA key exists in .secrets; refusing to replace a partial key pair." >&2; exit 1; \
		fi; \
		umask 077; \
		openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .secrets/jwt_private_key; \
		openssl pkey -in .secrets/jwt_private_key -pubout -out .secrets/jwt_public_key; \
	fi
	chmod 600 .secrets/jwt_private_key
	chmod 644 .secrets/jwt_public_key

delete-keys:
	rm -f .secrets/jwt_private_key .secrets/jwt_public_key
	rmdir .secrets 2>/dev/null || true

regenerate-keys:
	$(MAKE) delete-keys
	$(MAKE) keys

# Запуск приложения в контейнере CI из checkout исходников
start: keys
	SPRING_PROFILES_ACTIVE=dev ./gradlew --no-daemon bootRun

# Запуск в dev режиме на Linux
run-dev: keys
	SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun

# Запуск в dev режиме на Windows
run-dev-win:
	.\gradlew bootRun

# Сборка исполняемого JAR (для локального запуска или деплоя)
setup: keys
	./gradlew --no-daemon clean bootJar

# Запуск локально из собранного JAR
start-jar: setup
	java -jar build/libs/app.jar

lint:
	./gradlew spotlessCheck

lint-win:
	.\gradlew spotlessCheck
