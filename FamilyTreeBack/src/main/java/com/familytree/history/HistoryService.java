package com.familytree.history;

import com.familytree.auth.AppUser;
import com.familytree.auth.AppUserRepository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class HistoryService {

    private final HistoryEntryRepository entries;
    private final AppUserRepository users;
    private final ObjectMapper mapper;

    public HistoryService(HistoryEntryRepository entries, AppUserRepository users, ObjectMapper mapper) {
        this.entries = entries;
        this.users = users;
        this.mapper = mapper;
    }

    public void log(Long treeId, Long userId, String entityType, Long entityId, String action, String label, Object snapshot) {
        String json = null;
        if (snapshot != null) {
            try {
                json = mapper.writeValueAsString(snapshot);
            } catch (JsonProcessingException e) {
                json = null;
            }
        }
        entries.save(new HistoryEntry(treeId, userId, entityType, entityId, action, label, json));
    }

    public List<HistoryDto> list(Long treeId, int limit) {
        Map<Long, String> names = new HashMap<>();
        return entries.findByTreeIdOrderByCreatedAtDesc(treeId, PageRequest.of(0, Math.min(limit, 500))).stream()
                .map(h -> new HistoryDto(h.getId(), h.getEntityType(), h.getEntityId(), h.getAction(), h.getLabel(),
                        h.getUserId() == null ? null : names.computeIfAbsent(h.getUserId(),
                                id -> users.findById(id).map(AppUser::getDisplayName).orElse(null)),
                        h.getCreatedAt()))
                .toList();
    }
}
