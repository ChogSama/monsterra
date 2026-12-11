# GENERAL_TEMPLATE.md

A reusable template for preparing, organizing, and answering questions
for project defenses, technical reviews, presentations, evaluations, and
other scenario-based assessments.

> **Purpose:** Turn a list of assessment questions into a consistent
> preparation guide that can be adapted to different projects,
> disciplines, technologies, and audiences.
>
> **How to use:** Replace the placeholders, remove sections that do not
> apply, and add project-specific evidence. Keep answers grounded in
> what the project actually implements; distinguish implemented features
> from planned or proposed improvements.

------------------------------------------------------------------------

## 1. Document Information

  ---------------------------------------------------------------------------------------------
  Field                               Details
  ----------------------------------- ---------------------------------------------------------
  Project / Subject                   `[PROJECT_OR_SUBJECT_NAME]`

  Assessment / Event                  `[DEFENSE / REVIEW / PRESENTATION / INTERVIEW / OTHER]`

  Team / Author                       `[NAME_OR_TEAM]`

  Course / Department / Organization  `[COURSE_OR_ORGANIZATION]`

  Date / Version                      `[DATE_AND_VERSION]`

  Main technologies / methods         `[TECHNOLOGIES_OR_METHODS]`
  ---------------------------------------------------------------------------------------------

## 2. Project Overview

### 2.1 Short Description

`[Describe the project in 2–5 sentences: what it does, who it is for, and what problem it addresses.]`

### 2.2 Goals and Scope

-   **Primary goal:** `[MAIN_GOAL]`
-   **Target users / stakeholders:** `[TARGET_USERS]`
-   **Core features or deliverables:** `[FEATURES_OR_DELIVERABLES]`
-   **In scope:** `[IN_SCOPE_ITEMS]`
-   **Out of scope:** `[OUT_OF_SCOPE_ITEMS]`

### 2.3 Architecture / Overall Approach

`[Summarize the system structure, workflow, methodology, or conceptual framework. Add a diagram or link if useful.]`

### 2.4 Important Design Decisions

  Decision         Reason                  Trade-off / Limitation
  ---------------- ----------------------- ------------------------
  `[DECISION_1]`   `[WHY_IT_WAS_CHOSEN]`   `[COST_OR_TRADE_OFF]`
  `[DECISION_2]`   `[WHY_IT_WAS_CHOSEN]`   `[COST_OR_TRADE_OFF]`

------------------------------------------------------------------------

## 3. Assessment Questions and Suggested Answers

Group questions by topic. Add, remove, or rename categories to suit the
assessment.

### Category: `[CATEGORY_NAME]`

#### Question `[NUMBER]`: `[QUESTION_TEXT]`

**Assessment focus**

`[What knowledge, skill, design decision, or learning outcome does this question evaluate?]`

**Suggested answer**

`[Provide a direct, structured answer. Explain the principle, how it is applied in this project, and why the approach is appropriate.]`

**Project-specific evidence**

-   **Relevant component / file / process:** `[NAME_OR_PATH]`
-   **Implementation example:**
    `[CODE_SNIPPET, SCREEN, DIAGRAM, DATA, OR WORKFLOW]`
-   **Observed result:** `[WHAT CAN BE DEMONSTRATED]`

**Key concepts to understand**

-   `[CONCEPT_1]`
-   `[CONCEPT_2]`
-   `[CONCEPT_3]`

**Possible follow-up questions**

1.  `[FOLLOW_UP_QUESTION_1]`
2.  `[FOLLOW_UP_QUESTION_2]`

**Limitations or alternative approaches**

`[Acknowledge relevant limitations and briefly explain what alternatives were considered or could be considered.]`

------------------------------------------------------------------------

#### Question `[NUMBER]`: `[QUESTION_TEXT]`

**Assessment focus**

`[ASSESSMENT_FOCUS]`

**Suggested answer**

`[SUGGESTED_ANSWER]`

**Project-specific evidence**

-   **Relevant component / file / process:** `[REFERENCE]`
-   **Implementation example:** `[EXAMPLE]`
-   **Observed result:** `[RESULT]`

**Key concepts to understand**

-   `[CONCEPT_1]`
-   `[CONCEPT_2]`

**Possible follow-up questions**

1.  `[FOLLOW_UP_QUESTION_1]`
2.  `[FOLLOW_UP_QUESTION_2]`

**Limitations or alternative approaches**

`[LIMITATIONS_OR_ALTERNATIVES]`

------------------------------------------------------------------------

## 4. Reusable Question Categories

Use whichever categories are relevant. A question may belong to more
than one category.

### 4.1 General Understanding

-   What problem does the project solve?
-   Who are its intended users or stakeholders?
-   What are its main objectives, features, and constraints?
-   What are the most important contributions or outcomes?

### 4.2 Architecture and Design

-   How is the project divided into components or layers?
-   What responsibilities belong to each component?
-   How do components communicate?
-   Which design principles or patterns are used, and why?
-   What alternatives were considered?

### 4.3 Implementation and Technical Decisions

-   How is a key feature implemented?
-   Why were the selected technologies, algorithms, or methods chosen?
-   How are errors, invalid inputs, and exceptional conditions handled?
-   What trade-offs were made?

### 4.4 Data, State, and Information Management

-   How is data represented, validated, stored, and retrieved?
-   How is consistency maintained?
-   How are access, privacy, and data integrity protected?
-   What happens when data is missing, invalid, duplicated, or
    unavailable?

### 4.5 Quality, Testing, and Reliability

-   How was correctness verified?
-   What kinds of tests were performed?
-   Which edge cases were considered?
-   How are defects detected and handled?
-   What evidence supports the project's reliability?

### 4.6 Performance and Scalability

-   What operations are most resource-intensive?
-   How is performance measured?
-   What bottlenecks or limits are known?
-   How might the solution scale as usage or data volume increases?

### 4.7 Security, Safety, and Responsible Use

-   What assets, users, or processes need protection?
-   What are the main risks and mitigations?
-   How are permissions, sensitive data, and unsafe inputs handled?
-   What ethical, legal, or operational constraints apply?

### 4.8 User Experience and Accessibility

-   How does the solution meet user needs?
-   How are usability and accessibility considered?
-   How are errors and system status communicated?
-   How was user feedback collected or incorporated?

### 4.9 Deployment and Operations

-   How is the project built, configured, deployed, and maintained?
-   What dependencies or infrastructure are required?
-   How are logs, monitoring, backups, and updates handled?
-   What would be required to move from a prototype to production?

### 4.10 Evaluation and Future Work

-   How is success measured?
-   What are the strongest results?
-   What limitations remain?
-   What improvements should be prioritized next, and why?

------------------------------------------------------------------------

## 5. Answer Construction Framework

For each question, build an answer using this sequence:

1.  **Direct response:** Answer the question in one or two clear
    sentences.
2.  **Principle:** Explain the relevant concept, method, or design
    rationale.
3.  **Project application:** Identify exactly where and how the project
    applies it.
4.  **Evidence:** Give a concrete example, demonstration, measurement,
    or artifact.
5.  **Trade-off:** Mention a meaningful limitation or alternative when
    relevant.
6.  **Conclusion:** State the benefit or lesson in the context of the
    project.

### Short oral-answer structure

> "We chose `[APPROACH]` because `[REASON]`. In our project, it is used
> in `[COMPONENT / WORKFLOW]`, where it `[WHAT IT DOES]`. For example,
> `[CONCRETE EVIDENCE]`. This gives us `[BENEFIT]`, although
> `[RELEVANT LIMITATION OR TRADE-OFF]`."

### Longer technical-answer structure

-   **Context:** What problem or requirement led to this decision?
-   **Concept:** What principle or technique is involved?
-   **Implementation:** How does the project implement it?
-   **Justification:** Why is this appropriate compared with
    alternatives?
-   **Verification:** How can the claim be tested or demonstrated?
-   **Limitations:** What does the approach not solve?

------------------------------------------------------------------------

## 6. Evidence and Demonstration Checklist

For every important claim, prepare evidence that can be shown or
explained.

-   [ ] Source code, configuration, or implementation reference
-   [ ] Architecture, process, or data-flow diagram
-   [ ] Screenshot, prototype, or live demonstration
-   [ ] Test case and expected result
-   [ ] Measured result or evaluation data
-   [ ] Relevant documentation or design rationale
-   [ ] Known limitation and an honest explanation

**Evidence index**

  ------------------------------------------------------------------------------------------
  Claim / Question  Evidence            Location                           Ready?
  ----------------- ------------------- ---------------------------------- -----------------
  `[CLAIM_1]`       `[EVIDENCE_TYPE]`   `[FILE / URL / SLIDE / SECTION]`   `[YES / NO]`

  `[CLAIM_2]`       `[EVIDENCE_TYPE]`   `[FILE / URL / SLIDE / SECTION]`   `[YES / NO]`
  ------------------------------------------------------------------------------------------

------------------------------------------------------------------------

## 7. Preparation and Review Checklist

### Content

-   [ ] Every question has a direct answer.
-   [ ] Answers explain both the underlying concept and its project
    application.
-   [ ] Technical terms are used correctly and can be explained simply.
-   [ ] Claims are supported by actual project evidence.
-   [ ] Implemented features are distinguished from planned features.
-   [ ] Limitations and trade-offs are acknowledged.

### Demonstration

-   [ ] The project can be launched or its key artifacts can be opened.
-   [ ] Important features can be demonstrated reliably.
-   [ ] Relevant files, diagrams, test results, and metrics are easy to
    find.
-   [ ] A fallback is prepared in case a live demonstration fails.

### Presentation

-   [ ] Answers are concise before adding detail.
-   [ ] Each team member understands the parts they may be asked about.
-   [ ] Likely follow-up questions have been rehearsed.
-   [ ] The presentation fits the allocated time.

------------------------------------------------------------------------

## 8. Glossary

  Term         Definition in this project
  ------------ -------------------------------
  `[TERM_1]`   `[PLAIN-LANGUAGE_DEFINITION]`
  `[TERM_2]`   `[PLAIN-LANGUAGE_DEFINITION]`
  `[TERM_3]`   `[PLAIN-LANGUAGE_DEFINITION]`

## 9. Known Limitations and Future Improvements

  --------------------------------------------------------------------------------
  Current limitation Impact            Possible          Priority
                                       improvement       
  ------------------ ----------------- ----------------- -------------------------
  `[LIMITATION_1]`   `[IMPACT]`        `[IMPROVEMENT]`   `[HIGH / MEDIUM / LOW]`

  `[LIMITATION_2]`   `[IMPACT]`        `[IMPROVEMENT]`   `[HIGH / MEDIUM / LOW]`
  --------------------------------------------------------------------------------

## 10. Final Notes

`[Add reminders, references, unresolved questions, or other preparation notes.]`

------------------------------------------------------------------------

## Adaptation Guidelines

To make this template useful across different future scenarios:

1.  **Keep the structure, replace the domain.** The same
    question-and-answer format works for software projects, research,
    business proposals, engineering designs, case studies, and creative
    work.
2.  **Write assessment criteria as observable abilities.** Prefer "Can
    explain and justify the selected approach" over vague criteria such
    as "Understands the topic."
3.  **Require project-specific evidence.** A technically correct
    definition is not enough; connect the answer to an actual decision,
    artifact, result, or demonstration.
4.  **Avoid presenting suggestions as facts.** Label unimplemented ideas
    as proposed improvements or future work.
5.  **Adjust the depth to the audience.** Explain the core idea plainly,
    then add technical detail for specialist questions.
6.  **Add follow-ups for important topics.** Prepare to explain why an
    approach was selected, what alternatives exist, what can fail, and
    how success is verified.
7.  **Remove irrelevant sections.** This is a modular template, not a
    requirement to answer every prompt in every category.