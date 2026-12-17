<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de=.lang == "de">
<@layout.page titleKey="keys.title">
    <#if issued??>
        <p role="status">${de?then("Jetzt kopieren. Der Schlüssel wird nur einmal angezeigt.", "Copy now. The key is shown only once.")}</p>
        <code>${issued}</code>
    </#if>
    <#if invalid??><p role="alert">${de?then("Eingaben oder Gültigkeit prüfen.", "Check the details and expiry date.")}</p></#if>
    <form method="post" action="<@spring.url '/keys'/>">
        <@layout.csrf/>
        <label>${de?then("Bezeichnung", "Name")} <input name="name" maxlength="80" required></label>
        <label>${de?then("Ablauf", "Expiry")} (00:00 UTC)
            <input type="date" name="expiresAt" value="${expiry}" required>
        </label>
        <fieldset>
            <legend>${de?then("Berechtigungen", "Permissions")}</legend>
            <#list permissions as permission>
                <label><input type="checkbox" name="permissions" value="${permission}" <#if permission?string == "READ">checked</#if>> ${permission}</label>
            </#list>
        </fieldset>
        <button type="submit">${de?then("Schlüssel erstellen", "Create key")}</button>
    </form>
    <#list keys as key>
        <section>
            <h2>${key.name()} · <code>${key.prefix()}…</code></h2>
            <p>${key.permissions()?join(", ")}</p>
            <p>${de?then("Erstellt von", "Created by")} ${key.createdBy()} · ${key.createdAt()}</p>
            <p>${de?then("Zuletzt verwendet", "Last used")} · ${(key.lastUsedAt())!"—"}</p>
            <p>${de?then("Ablauf", "Expiry")} · ${key.expiresAt()}</p>
            <#if key.activeAt(now)>
                <p>${de?then("Aktiv", "Active")}</p>
                <form method="post" action="<@spring.url '/keys/'+key.id()+'/rotate'/>">
                    <@layout.csrf/>
                    <button type="submit">${de?then("Ersetzen", "Rotate")}</button>
                </form>
                <form method="post" action="<@spring.url '/keys/'+key.id()+'/revoke'/>">
                    <@layout.csrf/>
                    <button type="submit">${de?then("Widerrufen", "Revoke")}</button>
                </form>
            <#elseif key.revokedAt()??>
                <p>${de?then("Widerrufen", "Revoked")} · ${key.revokedAt()}</p>
            <#else>
                <p>${de?then("Abgelaufen", "Expired")}</p>
            </#if>
        </section>
    </#list>
</@layout.page>
