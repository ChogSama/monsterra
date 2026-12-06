# Project Architecture

## 1. Architecture Overview

This project using a Domain-Driven Design (DDD) Layered Architecture combined with a State Machine and Event-Driven design.

---

## 2. Tech stack

* **Language & JDK:** Java 21 (LTS)
* **UI & Graphics:** JavaFX 21.0.6
* **Build & Dependency Management:** Apache Maven & Maven Wrapper
* **Data & Persistence:** Gson 2.13.1 & SQLite JDBC 3.49.1.0 (embedded relational database)
* **Testing:** JUnit 5.11.4

---

## 3. Project Structure

### 3.1. Project Structure

```text
MONSTERRA/
├── docs                                # Project documentation
├── src/
│   ├── main/                           # Main source code for MONSTERRA app
│   │   ├── java/com/monsterra/
│   │   └── resources/                  # Static assets
│   └── test/                           # Automatic Test
│       ├── java/com/monsterra/
│       └── resource/
├── ARCHITECTURE.md                     # Project architecture overview and design patterns
├── pom.xml                             # Maven configuration and dependencies
└── README.md                           # Project overview and quick start guide
```

### 3.2. java/com/monsterra Structure (`MONSTERRA/src/main/java/com/monsterra/`)

```text
java/com/monsterra/
├── application/            # The orchestration layer responsible for executing game use cases
│   ├── port/               # Output interfaces implemented by infrastructure
│   └── usecase/            # Orchestrating player actions and game flows
│
├── common/                 # Cross-layer values without gameplay or UI behavior
│   └── settings/           # Runtime settings shared by application and UI
│
├── domain/                 # Game entities, state, and pure gameplay rules
│   ├── exception/          # Domain errors and invalid-action failures
│   ├── mechanic/
│   │   ├── battle/         # Engine, rules, calculators, and AI policies
│   │   │   └── ai/         # Battle AI policies and player-pattern analysis
│   │   ├── collection/     # Team and collection rules
│   │   ├── progression/    # EXP, level-up, stat, and evolution rules
│   │   └── reward/         # Battle EXP and money formulas
│   ├── model/              # Battle, gym, item, monster, and player entities
│   └── state/              # Persistent game state and world progress
│
├── infra/                  # Technical implementations of application ports
│   ├── loader/             # JSON catalog loader (species, areas, Gym/Boss/Region progression)
│   └── persistence/        # SQLite/Gson save adapter for runtime state
│
├── Main.java               # The composition root responsible for initializing dependencies, wiring all architectural layers together, and bootstrapping the game lifecycle.
│
└── ui/                     # The presentation layer responsible for user interaction, rendering the game interface, and managing UI state.
    ├── component/          # Reusable UI widgets & HUD elements
    ├── controller/         # Controllers handling layout events and forwarding user actions to use cases
    ├── navigation/         # Scene transitions and application-use-case wiring
    ├── overworld/          # Overworld presentation, map controls, and rendering
    ├── screen/             # Game screens and presentation logic
    └── theme/              # JavaFX theme and font setup
```

### 3.3. Resources Structure (`MONSTERRA/src/main/resources`)

```text
resources/             # Static assets
├── data/              # Static data assets without database
│   ├── entity/         # Bundled species catalog (species.json)
│   ├── map/           # Areas (areas.json) and Gym/Boss/Region progression (progression.json)
│   └── rule/
├── media/             # Media assets
│   ├── audio/         # Background musics (BGM) and sound effects (SFX)
│   ├── font/
│   ├── image/         # Sprites, sprite sheets, backgrounds, UI icons and visual effects (VFX)
│   └── video/         # Pre-rendered cutscenes and animated intro videos
└── ui/
    ├── css/
    └── fxml/
```

---

## 4. Dependency Rules

1. **Strict Unidirectional Dependencies:**
   * `ui/` ➔ depends on `application/` contracts and `common/`; screens do not call domain mechanics directly.
   * `application/` ➔ depends on `domain/` and `common/`.
   * `infra/` ➔ implements interfaces from `application/port/` and depends on `domain/` and `common/`.
   * `domain/` ➔ depends **only** on `common/` and standard Java libraries (`java.*`). **Zero imports from `javafx.*`, `infra/`, `application/`, or `ui/`.**
   * `common/` ➔ depends **only** on standard Java libraries (`java.*`).
2. **Composition Root (`Main.java`):**
   * All concrete implementations in `infra/` are instantiated in `Main.java` and injected into `application/` and `ui/` via constructor injection.
3. **Read-Only Classpath Resources:**
   * Everything inside `src/main/resources/` is strictly read-only at runtime. Dynamic runtime files (SQLite database files, save slots, user configuration) are persisted externally to the local filesystem via `infra/persistence/`.
4. **Static and Dynamic Data:**
   * Bundled species definitions are loaded through `infra/loader/` and exposed through `application/port/SpeciesRegistry`; persistence is accessed through `application/port/SavePort`.
   * The save adapter stores complete `domain/state/GameState` snapshots by slot ID and returns missing slots as empty results; application use cases, not JavaFX screens, create/load/delete save records.

---

## 5. AI Architecture

1. **AI Placement:** Battle AI is gameplay decision logic, so it belongs inside `domain/mechanic/battle/ai/`, not in a separate architectural layer. It may use domain battle state, snapshots, legal actions, and rules to choose an action.
2. **Layer Boundaries:** Domain AI policies must remain deterministic where practical and depend only on `domain/`, `common/`, and standard Java libraries. They must not depend on JavaFX, UI controllers, application use cases, or infrastructure implementations.
3. **Invocation:** The battle mechanic or engine invokes the AI policy with the relevant battle state and legal actions, then applies the selected action through normal domain rules. `application/` may coordinate the use case, but should not contain tactical decision rules.
4. **External AI Technology:** If an AI requires a remote service, a machine-learning runtime, or loading model files, keep the domain-facing contract in the appropriate inner layer and put the technical adapter/model-loading implementation in `infra/`. The domain must not depend on those technologies directly.

