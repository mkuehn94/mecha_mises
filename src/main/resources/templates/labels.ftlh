<#-- Preserve escaped diagnostics and codes from earlier versions when no label exists. -->
<#macro label group code>${springMacroRequestContext.getMessage(group + "." + code?string, code?string)}</#macro>
<#macro reason text><#list text?split(" · ") as part><@label "ignored" part/><#sep> · </#sep></#list></#macro>
<#macro wikiOperation protocol tool><#if protocol=="REST">${({"ping":"GET health","wiki_search":"POST search","wiki_get":"GET page"}[tool])!tool}<#else>${tool}</#if></#macro>
<#macro wikiHint status>${springMacroRequestContext.getMessage("wiki.http." + status, springMacroRequestContext.getMessage("wiki.http.other"))}</#macro>
