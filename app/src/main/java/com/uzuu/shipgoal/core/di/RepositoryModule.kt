package com.uzuu.shipgoal.core.di

import com.uzuu.shipgoal.data.repository.AppearanceRepositoryImpl
import com.uzuu.shipgoal.data.repository.ShipGoalRepositoryImpl
import com.uzuu.shipgoal.domain.repository.AppearanceRepository
import com.uzuu.shipgoal.domain.repository.ShipGoalRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton
    abstract fun bindLedger(impl: ShipGoalRepositoryImpl): ShipGoalRepository

    @Binds @Singleton
    abstract fun bindAppearance(impl: AppearanceRepositoryImpl): AppearanceRepository
}
