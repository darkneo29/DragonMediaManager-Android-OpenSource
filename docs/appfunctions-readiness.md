# AppFunctions Readiness Plan

This app does not depend on the alpha AppFunctions SDK yet. Instead, external automation is routed through `domain/actions`, which gives future AppFunctions, Tasker, shortcuts, widgets, and UI confirmation flows the same stable request/response contract.

## Integration Principle

Future AppFunctions should be thin adapters:

1. Parse AppFunction parameters.
2. Create a `MediaActionRequest`.
3. Execute it through `MediaActionExecutor`.
4. Return a structured response or deep link the user into a confirmation screen.

Repository calls should stay inside the action executor or narrower domain services, not inside SDK-specific adapters.

## Safety Levels

| Level | Meaning | Examples |
| --- | --- | --- |
| `READ_ONLY` | Can run without confirmation because it only reads app/service state. | download queue, wanted episodes, service configuration |
| `SAFE_WRITE` | Changes remote state but is low risk and reversible. | refresh library, trigger search, search missing subtitles |
| `CONFIRM_REQUIRED` | Adds or changes managed media and should be user-confirmed outside trusted automation contexts. | add movie, add TV show |
| `DANGEROUS` | Can remove files, stop services, or disrupt the server. Requires explicit in-app confirmation. | delete files, stop/restart containers |

## Natural Language Intent Map

| User phrasing examples | Internal request | Safety |
| --- | --- | --- |
| "How many movies do I have?", "Movie count" | `GetMovieCountRequest` | `READ_ONLY` |
| "Show Dune in my library", "Get movie 12" | `GetMovieInfoRequest` | `READ_ONLY` |
| "Find The Matrix", "Search for a movie called Alien" | `SearchMoviesRequest` | `READ_ONLY` |
| "Add The Matrix to Radarr" | `AddMovieRequest` | `CONFIRM_REQUIRED` |
| "Search for this movie", "Grab releases for movie 14" | `TriggerMovieSearchRequest` | `SAFE_WRITE` |
| "Refresh Radarr", "Update movie library" | `RefreshMoviesRequest` | `SAFE_WRITE` |
| "How many shows do I have?", "TV show count" | `GetSeriesCountRequest` | `READ_ONLY` |
| "Show info for Breaking Bad", "Get series 22" | `GetSeriesInfoRequest` | `READ_ONLY` |
| "Find a TV show called Foundation" | `SearchSeriesRequest` | `READ_ONLY` |
| "Add Foundation to Sonarr" | `AddSeriesRequest` | `CONFIRM_REQUIRED` |
| "Search missing episodes for this show" | `TriggerSeriesSearchRequest` | `SAFE_WRITE` |
| "Refresh Sonarr", "Update TV library" | `RefreshSeriesRequest` | `SAFE_WRITE` |
| "What's downloading?", "How long until downloads finish?" | `GetDownloadQueueRequest` | `READ_ONLY` |
| "What is missing?", "How many wanted items?" | `GetWantedCountRequest` | `READ_ONLY` |
| "Show missing episodes this week", "What episodes are wanted?" | `GetWantedEpisodesRequest` | `READ_ONLY` |
| "What subtitles am I missing?" | `GetSubtitleGapCountRequest` | `READ_ONLY` |
| "Search for all missing subtitles" | `SearchAllMissingSubtitlesRequest` | `SAFE_WRITE` |
| "List missing subtitles" | `GetSubtitleWantedListRequest` | `READ_ONLY` |
| "What services are configured?", "Can the app use Radarr?" | `GetServiceConfigurationRequest` | `READ_ONLY` |
| "How is the server doing?", "Show Docker status" | `GetServerStatusRequest` | `READ_ONLY` |
| "Test my connections" | `TestConnectionsRequest` | `READ_ONLY` |

## Future AppFunctions Rules

- Do not expose API keys, raw credentials, or full backup JSON through AppFunction responses.
- Prefer IDs, titles, years, statuses, dates, and app deep links in responses.
- Keep AppFunction descriptions broad enough for natural phrasing, but keep parameters narrow and typed.
- Route add/delete/container actions into confirmation UI unless the caller is an explicitly trusted automation path.
- Record all non-UI automation through `AutomationAuditRepository`.
- Keep Wear OS as a companion surface; AppFunctions should live in the phone `:app` module first.

## First SDK Adapter Candidates

1. `getServiceConfiguration`
2. `getDownloadQueue`
3. `getWantedEpisodes`
4. `searchMovies`
5. `searchSeries`
6. `addMovie` with confirmation
7. `addSeries` with confirmation
8. `getServerStatus`
