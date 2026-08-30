package com.founder.fileservice.exception.error.club;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class ClubBannerStateInvalidException extends FileException {

    public ClubBannerStateInvalidException(Integer fileId) {
        super(BusinessErrorCodes.CLUB_BANNER_STATE_INVALID,
                "Club banner cannot be confirmed in its current state: " + fileId);
    }
}
