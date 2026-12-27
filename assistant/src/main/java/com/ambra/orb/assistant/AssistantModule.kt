package com.ambra.orb.assistant

import com.ambra.orb.engine.OrbPanelContent
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AssistantModule {
    @Binds
    abstract fun bindEngine(engine: BackendAssistantEngine): AssistantEngine

    @Binds
    abstract fun bindPanel(panel: AssistantPanel): OrbPanelContent
}
