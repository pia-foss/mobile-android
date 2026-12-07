package com.kape.localprefs.api

import com.privateinternetaccess.account.model.response.DedicatedIPInformationResponse.DedicatedIPInformation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface DipStore {
    val dedicatedIps: StateFlow<List<DedicatedIPInformation>>

    // mapping protocol (String) to port (int)
    val dedicatedIpPorts: Flow<List<Map<String, List<Int>>>>
}