# Survey Management API

A REST API in C# and ASP.NET Core 8 where researchers create surveys, add questions, collect responses from participants and see the results.

**Stack:** C#, .NET 8, ASP.NET Core Web API, Entity Framework Core, MySQL (Pomelo provider), Swagger

## What it does

- **Researchers** register, log in and own their surveys.
- **Surveys** hold ordered questions. A question can be multiple choice, yes/no, rating or free text, and can be marked required.
- **Participants** submit a response with one answer per question.
- **Analytics** returns each survey's total responses, completion rate and average rating, plus per-question results: vote counts for every option, the average score for rating questions and the raw answers for text questions.

24 endpoints across 6 controllers:

| Controller | Endpoints |
|---|---|
| Researcher | register, log in, get by id |
| Survey | create, list, get, update, delete, list by researcher, get a full survey with its questions and options |
| Question | create, list by survey, get, update, delete |
| QuestionOption | create, list by question, update, delete |
| Response | submit, list by survey, get one with its answers |
| Analytics | survey summary, per-question results |

## Data model

Six tables mapped with Entity Framework Core:

```
Researcher 1──* Survey 1──* Question 1──* QuestionOption
                  │
                  └──* Response 1──* Answer ──> Question (and optionally QuestionOption)
```

Requests come in as DTOs (`DTOs/`), kept separate from the database models (`Models/`), so clients never send or receive entity classes directly.

## Run it

You need the .NET 8 SDK and a MySQL server.

1. Create an empty database called `SurveyDB`.
2. In `appsettings.json`, replace `YOUR_PASSWORD` in `DefaultConnection` with your MySQL password.
3. Create the tables and start the API:

```bash
dotnet tool install --global dotnet-ef
dotnet ef migrations add InitialCreate
dotnet ef database update
dotnet run
```

4. Open `http://localhost:5154/swagger` to try every endpoint in Swagger UI.

The API allows requests from an Angular front end at `http://localhost:4200` (CORS policy in `Program.cs`).

## Screenshots

Swagger UI with the endpoints and request schemas:

![Analytics, Question and QuestionOption endpoints](docs/swagger-1.png)
![Researcher, Response and Survey endpoints](docs/swagger-2.png)

## What I'd add next

- Hash passwords with BCrypt and issue JWTs on login (passwords are currently compared as plain text)
- Check required questions when a response is submitted
- Unit and integration tests with xUnit
