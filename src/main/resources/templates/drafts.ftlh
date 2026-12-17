<#import "labels.ftlh" as labels>
<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="drafts.title">
    <#if result??>
        <p role="status" class="notice <#if !["posted", "denied", "edited"]?seq_contains(result)>error</#if>">
            <#if result == "edited">${(.lang=="de")?then("Entwurf gespeichert.","Draft saved.")}
            <#elseif result == "invalid">${(.lang=="de")?then("Ungültige Antwort.","Invalid reply.")}
            <#else><@spring.message "drafts.result.${result}"/></#if> <#if detail??>${detail}</#if>
        </p>
    </#if>
    <#assign de=.lang == "de">
    <#if checkPolicy??><#include "reconciliation.ftlh"></#if>
    <#list drafts as draft>
        <article>
            <@layout.mention draft.mention()/>
            <p class="label"><@spring.message "drafts.reply"/> · ${draft.writtenAt()}</p>
            <p class="reply">${draft.text()}</p>
            <#if draft.revisions()?has_content>
                <details>
                    <summary>${de?then("Änderungen","Edits")} · ${draft.version()}</summary>
                    <#list draft.revisions() as edit>
                        <p>${edit.editor().name()} · ${edit.at()}</p>
                        <blockquote>${edit.previous().value()}</blockquote>
                    </#list>
                </details>
            </#if>
            <#if draft.status() == "pending">
                <details>
                    <summary>${de?then("Bearbeiten","Edit")}</summary>
                    <form method="post" action="<@spring.url "/drafts/${draft.id()}/edit"/>">
                        <@layout.csrf/>
                        <input type="hidden" name="version" value="${draft.version()?c}">
                        <textarea aria-label="${de?then("Antwort","Reply")}" name="text" rows="4" required>${draft.text()}</textarea>
                        <button type="submit">${de?then("Entwurf speichern","Save draft")}</button>
                    </form>
                </details>
            </#if>
            <#if draft.sources()?has_content>
                <details>
                    <summary><@spring.message "drafts.sources"/> (${draft.sources()?size})</summary>
                    <#list draft.sources() as source>
                        <h3>${source.title()}</h3>
                        <p class="passage">${source.passage()}</p>
                    </#list>
                </details>
            </#if>
            <#if draft.status() == "approved">
                <#list pendingChecks![] as check>
                    <#if check.draftId() == draft.id()>
                        <p>${de?then("Automatische Prüfungen","Automatic checks")} ${check.attempts()} / ${checkPolicy.maxAttempts()} · <@labels.label "check" check.status()/>
                            <#if check.lastCheck()??> · ${check.lastCheck()?string}</#if>
                            <#if check.paging()> · ${de?then("Weitere Seiten offen","More pages pending")}</#if>
                        </p>
                    </#if>
                </#list>
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/check"/>">
                    <@layout.csrf/>
                    <button type="submit">${de?then("Veröffentlichung prüfen","Check publication")}</button>
                </form>
                <p class="error"><@spring.message "drafts.notPostedYet"/> ${draft.reviewedBy()}</p>
            </#if>
            <div class="actions">
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/post"/>">
                    <@layout.csrf/>
                    <input type="hidden" name="version" value="${draft.version()?c}">
                    <input type="hidden" name="requestId" value="${requestId}">
                    <input type="hidden" name="retry" value="${(draft.status() == 'approved')?c}">
                    <button type="submit" class="primary"><@spring.message (draft.status() == "approved")?then("drafts.tryAgain", "drafts.post")/></button>
                </form>
                <form method="post" action="<@spring.url "/drafts/${draft.id()}/deny"/>">
                    <@layout.csrf/>
                    <input type="hidden" name="version" value="${draft.version()?c}">
                    <button type="submit"><@spring.message "drafts.deny"/></button>
                </form>
            </div>
        </article>
    <#else>
        <p><@spring.message "drafts.none"/></p>
    </#list>
</@layout.page>
