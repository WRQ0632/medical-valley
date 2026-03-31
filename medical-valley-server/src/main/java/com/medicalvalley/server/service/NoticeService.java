package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.notice.NoticeItem;
import com.medicalvalley.server.modules.notice.NoticeUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoticeService {

    private final ParkQueryMapper parkQueryMapper;

    public NoticeService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<NoticeItem> listNotices(String range) {
        return PageResponse.of(parkQueryMapper.listNotices(range));
    }

    public NoticeItem getNotice(long id) {
        return parkQueryMapper.getNotice(id);
    }

    @Transactional
    public NoticeItem createNotice(NoticeUpsertRequest request) {
        long id = parkQueryMapper.nextNoticeId();
        parkQueryMapper.insertNotice(
            id, request.title().trim(), request.type().trim(), request.content().trim(),
            request.status().trim(), normalizeNoticePublishTime(request.publishDate()),
            request.publishDate().trim(), request.publisher().trim(), request.views() == null ? 0 : request.views()
        );
        return parkQueryMapper.getNotice(id);
    }

    @Transactional
    public NoticeItem updateNotice(long id, NoticeUpsertRequest request) {
        NoticeItem current = parkQueryMapper.getNotice(id);
        if (current == null) {
            throw new IllegalArgumentException("公告不存在");
        }
        parkQueryMapper.updateNotice(
            id, request.title().trim(), request.type().trim(), request.content().trim(),
            request.status().trim(), normalizeNoticePublishTime(request.publishDate()),
            request.publishDate().trim(), request.publisher().trim(), request.views() == null ? 0 : request.views()
        );
        return parkQueryMapper.getNotice(id);
    }

    @Transactional
    public void deleteNotice(long id) {
        NoticeItem current = parkQueryMapper.getNotice(id);
        if (current == null) {
            throw new IllegalArgumentException("公告不存在");
        }
        parkQueryMapper.deleteNotice(id);
    }

    private String normalizeNoticePublishTime(String publishDate) {
        return publishDate.trim() + " 09:00";
    }
}
