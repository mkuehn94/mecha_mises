<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>

<@layout.page titleKey="finished.title">
    <#list drafts as draft>
        <article>
            <p>
                <strong><@spring.message "finished.${draft.status()}"/></strong>
                <#if draft.reviewedBy()??>· ${draft.reviewedBy()}</#if>
                <#if draft.replyId()??>· <@layout.postLink draft.replyId()/></#if>
            </p>
            <@layout.mention draft.mention()/>
            <p class="label"><@spring.message "drafts.reply"/> · ${draft.writtenAt()}</p>
            <p class="reply">${draft.text()}</p>
        </article>
    <#else>
        <p><@spring.message "finished.none"/></p>
    </#list>
</@layout.page>
