# 2. HTML-sivut Qutella

Springissä sivut tehtiin Thymeleafilla. Quarkusissa samaan käytetään **Qutea**. Sivupohjat ovat samassa paikassa kuin ennenkin, eli kansiossa `src/main/resources/templates/`.

## Kontrolleri

| Spring | Quarkus |
|---|---|
| `@Controller` | `@Path("/")` luokalla |
| `@GetMapping("/tapahtumat")` | `@GET` + `@Path("/tapahtumat")` |
| `@PostMapping` | `@POST` |
| `@PathVariable` | `@PathParam` |
| `@RequestParam` | `@QueryParam` tai lomakkeelle `@FormParam` |
| `@Autowired` | `@Inject` |
| `model.addAttribute(...)` + `return "tapahtumat"` | `return Templates.tapahtumat(...)` |
| `return "redirect:/tapahtumat"` | `return Response.seeOther(URI.create("/tapahtumat")).build()` |

`Templates.java` listaa kaikki sivut. Metodin nimi on HTML-tiedoston nimi, ja parametrit ovat ne tiedot, jotka sivulle annetaan:

```java
public static native TemplateInstance tapahtumat(List<Tapahtuma> tapahtumat);
//                                     ^ templates/tapahtumat.html    ^ sivulla {tapahtumat}
```

## Sivupohja

| Thymeleaf | Qute |
|---|---|
| `th:text="${t.otsikko}"` | `{t.otsikko}` |
| `th:each="t : ${tapahtumat}"` | `{#for t in tapahtumat} … {/for}` |
| `th:if="${ehto}"` | `{#if ehto} … {/if}` |
| `th:replace="fragments/header :: header"` | `{#include pohja} … {/include}` |

`pohja.html` sisältää yläpalkin ja Bootstrapin. Muut sivut alkavat rivillä `{#include pohja}`, ja niiden sisältö menee pohjan kohtaan `{#insert}{/insert}`.
