<#import "/spring.ftl" as spring>

<#-- The frame around every page. -->
<#macro page titleKey>
<!DOCTYPE html>
<html lang="<@spring.message "language"/>">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><@spring.message titleKey/> · Mecha Mises</title>
    <link rel="stylesheet" href="<@spring.url "/style.css"/>">
</head>
<body>
<main>
    <h1>Mecha Mises</h1>
    <#nested>
</main>
</body>
</html>
</#macro>

<#-- Proves that a form was sent from our own page. Every form that posts needs it. -->
<#macro csrf>
<input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
</#macro>
