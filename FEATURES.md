# Features — smart-expense

| Feature | Catégorie | Variables | Fichiers impactés |
| --- | --- | --- | --- |
| postgresql | database | DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD | docker-compose.yml, docker-compose.prod.yml, src/main/resources/application.yml |
| openapi | api-docs | SWAGGER_SERVER_URL | src/main/resources/application.yml |
| actuator | observability | - | src/main/resources/application.yml |
| kafka | messaging | KAFKA_BOOTSTRAP_SERVERS, KAFKA_GROUP_ID | src/main/java/**/config/KafkaConfiguration.java |
| elasticsearch | search | ELASTICSEARCH_URI | src/main/java/**/config/ElasticsearchConfiguration.java |
| redis | cache | REDIS_HOST, REDIS_PORT | src/main/java/**/config/RedisConfiguration.java |
| docker | delivery | - | Dockerfile, docker-compose.yml, docker-compose.prod.yml |
| kernel-client | kernel | KERNEL_BASE_URL, KERNEL_CLIENT_ID, KERNEL_API_KEY, KERNEL_TENANT_ID | API_USAGE.md |
| github-actions | delivery | - | .github/workflows/ci.yml |
| liquibase | migration | LIQUIBASE_ENABLED | src/main/resources/db/changelog/db.changelog-master.yaml |

Ce fichier est généré par le moteur de features Yowyob. Il sert de contrat entre les choix Initializr et le code produit.
