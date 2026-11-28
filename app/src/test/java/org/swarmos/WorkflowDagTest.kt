package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.domain.model.ExecutionPolicy
import org.swarmos.domain.model.TaskTypes
import org.swarmos.domain.model.WorkflowDefinition
import org.swarmos.domain.model.WorkflowEdge
import org.swarmos.domain.model.WorkflowNodeSpec
import org.swarmos.domain.workflow.ValidationResult
import org.swarmos.domain.workflow.WorkflowTemplates
import org.swarmos.domain.workflow.WorkflowValidator

class WorkflowDagTest {

    @Test
    fun `built-in Document Intelligence template passes validation`() {
        val result = WorkflowValidator.validate(WorkflowTemplates.DOCUMENT_INTELLIGENCE)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `built-in Media Triage template passes validation`() {
        val result = WorkflowValidator.validate(WorkflowTemplates.MEDIA_TRIAGE)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validator detects and rejects cyclic DAG`() {
        val cyclicWorkflow = WorkflowDefinition(
            workflowId = "cycle_test",
            version = 1,
            title = "Cyclic Workflow",
            description = "A -> B -> C -> A",
            nodes = listOf(
                WorkflowNodeSpec("node_a", "A", TaskTypes.IMAGE_NORMALIZE),
                WorkflowNodeSpec("node_b", "B", TaskTypes.OCR_MLKIT),
                WorkflowNodeSpec("node_c", "C", TaskTypes.TEXT_NORMALIZE)
            ),
            edges = listOf(
                WorkflowEdge("node_a", "node_b"),
                WorkflowEdge("node_b", "node_c"),
                WorkflowEdge("node_c", "node_a") // Cycle back to A!
            )
        )

        val result = WorkflowValidator.validate(cyclicWorkflow)
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).errors
        assertTrue(errors.any { it.contains("cycle", ignoreCase = true) })
    }

    @Test
    fun `validator rejects unallowlisted arbitrary code task types`() {
        val maliciousWorkflow = WorkflowDefinition(
            workflowId = "exploit_attempt",
            version = 1,
            title = "Remote Code Attempt",
            description = "Attempts to run shell command",
            nodes = listOf(
                WorkflowNodeSpec("bad_node", "Shell Code", "TASK_TYPE_EXEC_SHELL_SCRIPT")
            ),
            edges = emptyList()
        )

        val result = WorkflowValidator.validate(maliciousWorkflow)
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).errors
        assertTrue(errors.any { it.contains("unallowlisted", ignoreCase = true) })
    }

    @Test
    fun `validator detects duplicate node IDs`() {
        val duplicateIdWorkflow = WorkflowDefinition(
            workflowId = "dup_test",
            version = 1,
            title = "Duplicate IDs",
            description = "Has duplicate node ID",
            nodes = listOf(
                WorkflowNodeSpec("node_x", "Node 1", TaskTypes.OCR_MLKIT),
                WorkflowNodeSpec("node_x", "Node 2", TaskTypes.TEXT_NORMALIZE)
            ),
            edges = emptyList()
        )

        val result = WorkflowValidator.validate(duplicateIdWorkflow)
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).errors
        assertTrue(errors.any { it.contains("Duplicate node IDs", ignoreCase = true) })
    }

    @Test
    fun `validator detects edge pointing to unknown node`() {
        val brokenEdgeWorkflow = WorkflowDefinition(
            workflowId = "broken_edge",
            version = 1,
            title = "Broken Edge",
            description = "Points to non-existent node",
            nodes = listOf(
                WorkflowNodeSpec("node_1", "Node 1", TaskTypes.OCR_MLKIT)
            ),
            edges = listOf(
                WorkflowEdge("node_1", "non_existent_node")
            )
        )

        val result = WorkflowValidator.validate(brokenEdgeWorkflow)
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).errors
        assertTrue(errors.any { it.contains("unknown node", ignoreCase = true) })
    }

    @Test
    fun `topological order resolves correctly for Document Intelligence template`() {
        val order = WorkflowValidator.getTopologicalOrder(WorkflowTemplates.DOCUMENT_INTELLIGENCE)
        org.junit.Assert.assertNotNull(order)
        assertEquals(4, order!!.size)
        // Order must be: normalize_img -> ocr_exec -> text_clean -> redaction_preview
        assertEquals(listOf("normalize_img", "ocr_exec", "text_clean", "redaction_preview"), order)
    }

    @Test
    fun `topological order verifies root executes before children in Media Triage`() {
        val order = WorkflowValidator.getTopologicalOrder(WorkflowTemplates.MEDIA_TRIAGE)
        org.junit.Assert.assertNotNull(order)
        assertEquals(3, order!!.size)
        // normalize_prep must be index 0
        assertEquals("normalize_prep", order[0])
        assertTrue(order.contains("text_clean"))
        assertTrue(order.contains("ocr_text"))
    }

    @Test
    fun `topological order returns null for cyclic workflow`() {
        val cyclicWorkflow = WorkflowDefinition(
            workflowId = "cycle_test",
            version = 1,
            title = "Cyclic Workflow",
            description = "A -> B -> A",
            nodes = listOf(
                WorkflowNodeSpec("node_a", "A", TaskTypes.IMAGE_NORMALIZE),
                WorkflowNodeSpec("node_b", "B", TaskTypes.OCR_MLKIT)
            ),
            edges = listOf(
                WorkflowEdge("node_a", "node_b"),
                WorkflowEdge("node_b", "node_a")
            )
        )
        val order = WorkflowValidator.getTopologicalOrder(cyclicWorkflow)
        org.junit.Assert.assertNull(order)
    }
}

