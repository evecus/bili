package com.bili.feature.my

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.data.BiliRepository
import com.bili.core.data.DownloadRepository
import com.bili.core.model.DownloadEntry
import com.bili.core.model.DownloadTask
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel
    @Inject
    constructor(
        private val downloadRepository: DownloadRepository,
        private val repository: BiliRepository,
    ) : ViewModel() {
        private val _entries = MutableStateFlow<List<DownloadEntry>>(emptyList())
        val entries: StateFlow<List<DownloadEntry>> = _entries.asStateFlow()

        val tasks: StateFlow<List<DownloadTask>> = downloadRepository.tasks

        /** 扫描本地缓存目录。 */
        fun refresh() {
            viewModelScope.launch {
                _entries.value = downloadRepository.entries()
            }
        }

        fun delete(entry: DownloadEntry) {
            downloadRepository.delete(entry)
            refresh()
        }
    }
