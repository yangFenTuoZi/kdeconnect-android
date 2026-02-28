package org.kde.kdeconnect.helpers.preferences

import org.koin.dsl.module

val preferenceRepoModule = module {
    single { PreferencesDataStore(get()) }
}