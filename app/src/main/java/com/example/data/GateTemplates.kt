package com.example.data

data class GateBlueprint(
    val gateIndex: Int,
    val title: String,
    val exitRule: String,
    val defaultDeliverables: List<String>
)

object GateTemplates {

    val gateNames: List<String> = listOf(
        "Ideation",
        "Strategy",
        "Architecture",
        "Engineering & Design",
        "Build / Operations"
    )

    fun blueprintsFor(type: ProjectType): List<GateBlueprint> = when (type) {
        ProjectType.APP -> listOf(
            GateBlueprint(
                gateIndex = 1,
                title = "Ideation",
                exitRule = "Confirm problem statement and user interviews before scoping.",
                defaultDeliverables = listOf(
                    "Problem statement",
                    "User interviews & pain validation"
                )
            ),
            GateBlueprint(
                gateIndex = 2,
                title = "Strategy",
                exitRule = "Lock scoped MVP spec and cut non-essential features.",
                defaultDeliverables = listOf(
                    "Scoped MVP specification",
                    "Success criteria & budget lock"
                )
            ),
            GateBlueprint(
                gateIndex = 3,
                title = "Architecture",
                exitRule = "Verify system diagram and data schema before engineering.",
                defaultDeliverables = listOf(
                    "System architecture diagram",
                    "Data schema & security rules"
                )
            ),
            GateBlueprint(
                gateIndex = 4,
                title = "Engineering & Design",
                exitRule = "Confirm testable build passes QA and UI review.",
                defaultDeliverables = listOf(
                    "Design system & interactive UI",
                    "Testable build verified"
                )
            ),
            GateBlueprint(
                gateIndex = 5,
                title = "Build / Operations",
                exitRule = "Verify live release and production telemetry metrics.",
                defaultDeliverables = listOf(
                    "Live app deployment",
                    "Metrics & monitoring active"
                )
            )
        )

        ProjectType.VILLA -> listOf(
            GateBlueprint(
                gateIndex = 1,
                title = "Ideation",
                exitRule = "Confirm project brief and shortlisted site candidates.",
                defaultDeliverables = listOf(
                    "Design brief & room program",
                    "Site candidates evaluated"
                )
            ),
            GateBlueprint(
                gateIndex = 2,
                title = "Strategy",
                exitRule = "Approve go/no-go budget including 10-15% contingency.",
                defaultDeliverables = listOf(
                    "Go/no-go feasibility & budget",
                    "10-15% contingency reserve confirmed"
                )
            ),
            GateBlueprint(
                gateIndex = 3,
                title = "Architecture",
                exitRule = "Verify concept plans alongside soil and structural reports.",
                defaultDeliverables = listOf(
                    "Concept architectural plans",
                    "Soil & structural engineering report"
                )
            ),
            GateBlueprint(
                gateIndex = 4,
                title = "Engineering & Design",
                exitRule = "Finalize permit-ready drawings and bill of quantities.",
                defaultDeliverables = listOf(
                    "Permit-ready construction drawings",
                    "Detailed bill of quantities"
                )
            ),
            GateBlueprint(
                gateIndex = 5,
                title = "Build / Operations",
                exitRule = "Verify contractor sign-off, inspections, and completion certificate.",
                defaultDeliverables = listOf(
                    "Signed contractor contract",
                    "Site inspections passed",
                    "Completion certificate issued"
                )
            )
        )

        ProjectType.STARTUP -> listOf(
            GateBlueprint(
                gateIndex = 1,
                title = "Ideation",
                exitRule = "Validate painful problem directly from customer conversations.",
                defaultDeliverables = listOf(
                    "Customer conversation notes",
                    "Validated problem thesis"
                )
            ),
            GateBlueprint(
                gateIndex = 2,
                title = "Strategy",
                exitRule = "Lock lean plan with explicit testable assumptions.",
                defaultDeliverables = listOf(
                    "Lean operating plan",
                    "Testable risk assumptions"
                )
            ),
            GateBlueprint(
                gateIndex = 3,
                title = "Architecture",
                exitRule = "Verify operating blueprint and unit economics.",
                defaultDeliverables = listOf(
                    "Operating blueprint",
                    "Unit economics & pricing model"
                )
            ),
            GateBlueprint(
                gateIndex = 4,
                title = "Engineering & Design",
                exitRule = "Deliver an MVP a real customer can use end-to-end.",
                defaultDeliverables = listOf(
                    "Customer-usable MVP",
                    "Onboarding & feedback loop"
                )
            ),
            GateBlueprint(
                gateIndex = 5,
                title = "Build / Operations",
                exitRule = "Confirm first revenue and a repeatable acquisition channel.",
                defaultDeliverables = listOf(
                    "First paying customer revenue",
                    "Repeatable acquisition channel"
                )
            )
        )

        ProjectType.CUSTOM -> listOf(
            GateBlueprint(
                gateIndex = 1,
                title = "Ideation",
                exitRule = "Define problem brief and explicit gate exit criteria.",
                defaultDeliverables = listOf(
                    "Project brief & problem scope",
                    "Stakeholder alignment"
                )
            ),
            GateBlueprint(
                gateIndex = 2,
                title = "Strategy",
                exitRule = "Approve scope, budget envelope, and timeline commitment.",
                defaultDeliverables = listOf(
                    "Scoped execution plan",
                    "Budget & contingency check"
                )
            ),
            GateBlueprint(
                gateIndex = 3,
                title = "Architecture",
                exitRule = "Verify technical or operational blueprint before build.",
                defaultDeliverables = listOf(
                    "System or operating blueprint",
                    "Dependencies & risk map"
                )
            ),
            GateBlueprint(
                gateIndex = 4,
                title = "Engineering & Design",
                exitRule = "Complete production specs and testable deliverable.",
                defaultDeliverables = listOf(
                    "Detailed build specifications",
                    "Testable build review"
                )
            ),
            GateBlueprint(
                gateIndex = 5,
                title = "Build / Operations",
                exitRule = "Sign off live delivery and handover metrics.",
                defaultDeliverables = listOf(
                    "Live execution verified",
                    "Operational handoff complete"
                )
            )
        )
    }

    fun auditGate(gate: Gate): GateAuditResult {
        val missing = gate.deliverables.filter { !it.done }
        val completed = gate.deliverables.count { it.done }
        val total = gate.deliverables.size
        val passed = total > 0 && missing.isEmpty()
        return GateAuditResult(
            gateIndex = gate.gateIndex,
            gateTitle = gate.title,
            passed = passed,
            completedCount = completed,
            totalCount = total,
            missingDeliverables = missing
        )
    }

    fun buildHandoffBlock(
        project: Project,
        gates: List<Gate>,
        logs: List<ProjectLog>,
        nextAction: String
    ): String {
        val currentGateDoc = gates.firstOrNull { it.gateIndex == project.currentGate }
        val completedDeliverables = gates.flatMap { gate ->
            gate.deliverables.filter { it.done }.map { "G${gate.gateIndex}: ${it.title}" }
        }
        val decisions = logs.filter { it.kindEnum() == LogKind.DECISION }.map { it.title }
        val assumptions = logs.filter { it.kindEnum() == LogKind.ASSUMPTION || it.kindEnum() == LogKind.CHANGE }
            .map { "${it.title}${if (it.detail.isNotBlank()) " (${it.detail})" else ""}" }
        val questions = logs.filter { it.kindEnum() == LogKind.QUESTION }.map { it.title }

        return buildString {
            appendLine("PROJECT STATE")
            appendLine("name: ${project.name}")
            appendLine("type: ${project.typeEnum().label} | status: ${project.statusEnum().label}")
            appendLine("intake: ${project.location} | ${project.budget} | ${project.timeline} | ${project.builder}")
            appendLine("current_gate: G${project.currentGate} - ${currentGateDoc?.title ?: gateNames.getOrElse(project.currentGate - 1) { "Gate ${project.currentGate}" }}")
            appendLine("deliverables_done (${completedDeliverables.size}): ${if (completedDeliverables.isEmpty()) "none" else completedDeliverables.joinToString("; ")}")
            appendLine("decisions (${decisions.size}): ${if (decisions.isEmpty()) "none" else decisions.joinToString("; ")}")
            appendLine("assumptions (${assumptions.size}): ${if (assumptions.isEmpty()) "none" else assumptions.joinToString("; ")}")
            appendLine("open_questions (${questions.size}): ${if (questions.isEmpty()) "none" else questions.joinToString("; ")}")
            append("next_action: ${nextAction.trim().ifBlank { "Audit current gate deliverables and confirm exit criteria." }}")
        }.take(3950)
    }
}
