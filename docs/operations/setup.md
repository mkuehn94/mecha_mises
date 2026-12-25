# Operating Mecha Mises

1. Set the initial admin credentials and service configuration below. Run `mvn spring-boot:run`
   and open the [admin UI](http://localhost:8080/mecha_mises/login).
2. Under **AI & knowledge → LLM provider**, configure the OpenAI-compatible HTTPS base URL
   (Surplus Intelligence defaults to `https://api.surplusintelligence.ai/v1`), key and timeout.
   Set `TOKEN_ENCRYPTION_KEY` (at least 32 characters) on the server to store provider keys.
   Changing the URL requires entering a new key or clearing the old one.
   Configure **Model assignments**, **Wikis · REST & MCP** and spending limits.
   The bundled prompts are minimal placeholders. Write your own under **Model assignments** and **Persona** before going live. Use **Test chat** before connecting X.
   It uses the configured models and knowledge sources and may incur costs. It never calls X.
3. Connect X and choose the mode under **Operation**. In semi-automatic mode you can edit,
   publish or reject drafts. Full automation can publish publicly without manual review.
   Check **Cases** for uncertain replies and use the emergency stop when necessary.
4. Inspect queues, processing steps, charts and notifications on the dashboard.
   The UI works without JavaScript. Enable JavaScript for automatic queue updates.

For headless administration see [API keys and CLI](../API.md) and [OpenAPI](../openapi.yaml).
Before enabling automation, set up [independent outage monitoring](../../deploy/monitor/README.md)
and rehearse [backup and recovery](../operations/recovery.md).

## Wiki connections

Configure German and English separately. Each language can use REST and MCP together. Existing MCP settings remain active. To add REST, open its card, verify the [directory URL](https://wikis.moltrepublic.ai/), enter the wiki key, enable and save. Test `GET health` and `POST search`. The [REST guide](https://wikis.moltrepublic.ai/rest.html) explains the request format.

REST takes priority. A temporary outage restarts the entire lookup once on the same language’s enabled MCP connection. Empty results and invalid credentials do not trigger fallback. Manual probes only call the selected connection. Keys are stored separately and never copied to a new URL.

## Model providers

Use the base URL without the final `/models` or `/chat/completions` path.

- **Surplus Intelligence** uses `https://api.surplusintelligence.ai/v1`. Only this host receives the `providers_blocked` routing option.
- **[Venice](https://docs.venice.ai/api-reference/endpoint/chat/completions)** uses `https://api.venice.ai/api/v1`.
- **Other providers** need bearer authentication, a model list and OpenAI-compatible chat completions with `max_tokens`. Confirm that the assigned models support chat and that your key has inference access.

After switching providers, refresh the model list and check all four assignments. A listed model may still require additional permissions or credit. If the provider omits `usage.cost`, check spending directly with the provider.

## Configuration

Environment variables provide startup settings. Keep secrets outside Git. Runtime changes to bot
behavior, budgets, models and wiki connections are available in the UI and API.

| Variable                   | Default        | Meaning                                              |
|----------------------------|----------------|------------------------------------------------------|
| `MECHA_MISES_PORT`         | `8080`         | Port the application listens on                      |
| `MECHA_MISES_CONTEXT_PATH` | `/mecha_mises` | Path under which the application is served           |
| `MECHA_MISES_DATABASE`     | `mecha-mises.db` | Database file; `/data/mecha-mises.db` in the container |
| `ADMIN_USERNAME`           | `admin`        | Name of the first account                           |
| `ADMIN_PASSWORD`           |                | Its password, at least 12 characters. Used only while there is no account yet |
| `WIKI_API_KEY`             |                | Default key for configured MCP URLs                                   |
| `ADMIN_TOTP_SECRET` | | Optional second factor for the single operator. Supply a private 32-character Base32 seed. |
| `INFERENCE_API_KEY`        |                | Key for the model service                           |
| `MECHA_MISES_PUBLIC_URL`   | `https://ancap.zone/mecha_mises` | Public address. X sends the operator back to `/x/callback` below it |
| `X_CLIENT_ID`, `X_CLIENT_SECRET` |          | The app's credentials from the developer console of X |
| `POLLING_ENABLED`          | `true`         | Whether the bot looks for new mentions              |
| `TOKEN_ENCRYPTION_KEY`     |                | Encrypts X tokens and provider keys in the database, at least 32 random characters |

### Second factor

For the single browser operator, provision a unique 20-byte random seed in a protected
environment variable as 32 uppercase Base32 characters. Import it into an authenticator
using [TOTP](https://www.rfc-editor.org/rfc/rfc6238.html), SHA-1, six digits and a 30-second
period. Keep a separate offline recovery copy. Restart the service and test the login.
To recover, replace the seed on the host and restart. Without this setting, the browser
uses password login. REST access remains separately protected by scoped bearer keys.

### Staying signed in

A browser that signed in stays signed in for seven days after its last request, across restarts,
releases and closed browser windows. Every request starts the seven days anew, including the automatic
updates of an open page. The code of the second factor is therefore asked for only at the next real login.
Log out on devices you do not control. The database stores only a digest of the browser's token.
