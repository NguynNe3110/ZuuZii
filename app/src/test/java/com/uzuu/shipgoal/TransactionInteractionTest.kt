package com.uzuu.shipgoal

import com.uzuu.shipgoal.core.navigation.transactionTarget
import com.uzuu.shipgoal.presentation.entry.*
import org.junit.Assert.*
import org.junit.Test

class TransactionInteractionTest {
    @Test fun aDragMustLandOnASide() {
        assertNull(transactionTarget(0f, -67f, false))
        assertNull(transactionTarget(51f, 0f, false))
        assertNull(transactionTarget(-52f, -168f, false))
        assertEquals(false, transactionTarget(-52f, -67f, false))
        assertEquals(true, transactionTarget(52f, -67f, false))
        assertEquals(false, transactionTarget(53f, -67f, true))
        assertEquals(true, transactionTarget(157f, -67f, true))
    }

    @Test fun backClosesTheInnerDialogBeforeOfferingToDiscard() {
        val vm = EntryViewModel()
        vm.onEvent(EntryUiEvent.Open("draft", null, false))
        vm.onEvent(EntryUiEvent.SelectCategory("Xăng xe"))
        vm.onEvent(EntryUiEvent.TypeDigits("12000"))
        vm.onEvent(EntryUiEvent.EditNote("Thử"))
        vm.onEvent(EntryUiEvent.ShowDialog(EntryDialog.CREATE_CATEGORY))
        assertNull(vm.onEvent(EntryUiEvent.RequestClose))
        assertNull(vm.uiState.value.dialog)
        assertNull(vm.onEvent(EntryUiEvent.RequestClose))
        assertEquals(EntryDialog.DISCARD, vm.uiState.value.dialog)
        assertNull(vm.onEvent(EntryUiEvent.RequestClose))
        assertEquals(12000L, vm.uiState.value.amount)
        assertEquals("Thử", vm.uiState.value.note)
        assertEquals(EntryResult.Cancel, vm.onEvent(EntryUiEvent.Cancel))
    }

    @Test fun switchingTypeClearsTheCategoryButKeepsTheDraft() {
        val vm = EntryViewModel()
        vm.onEvent(EntryUiEvent.Open("first", null, false))
        vm.onEvent(EntryUiEvent.SelectCategory("Xăng xe"))
        vm.onEvent(EntryUiEvent.EditNote("Ghi chú"))
        vm.onEvent(EntryUiEvent.SelectType(true))
        assertTrue(vm.uiState.value.category.isEmpty())
        assertNull(vm.onEvent(EntryUiEvent.RequestClose))
        assertEquals(EntryDialog.DISCARD, vm.uiState.value.dialog)
        vm.onEvent(EntryUiEvent.Open("second", null, true))
        assertEquals("", vm.uiState.value.note)
        assertEquals(EntryResult.Cancel, vm.onEvent(EntryUiEvent.RequestClose))
    }
}
