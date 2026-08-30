package com.founder.fileservice.exception.error.club;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class ClubBannerAccessDeniedException extends FileException {

    public ClubBannerAccessDeniedException(Integer fileId, Integer userId) {
        super(BusinessErrorCodes.CLUB_BANNER_ACCESS_DENIED,
                "User " + userId + " does not have access to club banner " + fileId);
    }
}
