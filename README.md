# Tema n. 1: La digitalizzazione dell’impresa
PW 16. Sviluppo di una applicazione full-stack API-based per un’organizzazione del settore sanitario

# Easy Doctor

Easy Doctor è un'applicazione web sviluppata per gestire e semplificare le visite mediche private di una clinica privata con più sedi.

La piattaforma permette ai pazienti di consultare i medici, prenotare appuntamenti e accedere ai propri referti tramite l'area privata.
L'area privata è  strutturata diversamente a seconda del tipo di utenza e del ruolo assegnato.

## Tecnologie utilizzate

- Frontend: HTML, CSS e JavaScript
- Backend: Java 21, Spring Boot
- Database: H2

## Avvio del progetto

Per avviare il backend:

```bash
cd backend
mvn spring-boot:run
```

Per avviare il frontend:

```bash
cd frontend
python -m http.server 5173
```

Il frontend è visibile in locale su http://localhost:5173.

Il database viene creato e popolato automaticamente al primo avvio con dati mockati.

## Documentazione API

Le API REST di Easy Doctor sono documentate tramite OpenAPI e Swagger UI.

Dopo aver avviato il backend, la documentazione è disponibile ai seguenti indirizzi:

- [Swagger UI](http://localhost:8080/swagger-ui.html)
- [OpenAPI](http://localhost:8080/v3/api-docs)
