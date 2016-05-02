# HPB Core Banking System (CBS)

Core banking back end for Harbor Point Bank.

## Build

    mvn clean package

Deploy `target/core-banking.war` to the WebSphere cell (see the deployment runbook on the wiki).

## Local development

Use the `local` profile with the embedded Derby DB. Ask Rahul for the WAS developer image.
