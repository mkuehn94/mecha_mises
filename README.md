# Mecha Mises

## Credits

Mecha Mises relies heavily on infrastructure built by **[otherfren](https://github.com/otherfren)**.
Learn more at [MoltRepublic](https://moltrepublic.ai/).

## Quick start

Mecha Mises answers X mentions in German or English using the matching wiki.

With Java 25 and Maven 3.9.9+, set `ADMIN_PASSWORD` (12+ characters) and run `mvn spring-boot:run`.

Open the [admin UI](http://localhost:8080/mecha_mises/login) as `admin`. Try **Test chat** before connecting X.

### Where to go next

- **[Setup](docs/operations/setup.md)** — Configure your LLM provider, wikis and spending limits before connecting X.
- **[REST API](docs/API.md)** — Create an API key and manage the bot from the command line. See [OpenAPI](docs/openapi.yaml) for all endpoints.
- **[Development](docs/development.md)** — Build the app, run tests and explore the architecture.
- **[License](LICENSE)** — Read the Zero-Clause BSD license.
