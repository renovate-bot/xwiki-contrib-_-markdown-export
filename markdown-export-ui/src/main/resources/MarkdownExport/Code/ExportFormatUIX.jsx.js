/*
 * See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * This is free software; you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as
 * published by the Free Software Foundation; either version 2.1 of
 * the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this software; if not, write to the Free
 * Software Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA
 * 02110-1301 USA, or see the FSF site: http://www.fsf.org.
 */
define('xwiki-markdown-export-messages', {
  prefix: 'markdownExport.',
  keys: [
    'title',
    'modal.close',
    'inProgress',
    'waiting',
    'canceling',
    'cancelFailed',
    'requestFailed',
    'download',
    'finish.success',
    'finish.problems',
    'finish.canceled',
    'log.summary',
    'log.incomplete'
  ]
});

define('xwiki-markdown-export-core-messages', {
  keys: ['cancel']
});

/**
 * Runs the Markdown export in a modal of its own, like the PDF export, when the Markdown format is chosen in the Export
 * modal: for the current page, or for the pages selected in the export tree. The modal shows the progress, lets the
 * user cancel the export, and downloads the Markdown file at the end.
 */
require([
  'jquery',
  'xwiki-meta',
  'xwiki-l10n!xwiki-markdown-export-messages',
  'xwiki-l10n!xwiki-markdown-export-core-messages',
  'xwiki-job-runner',
  'bootstrap'
], function($, xwikiMeta, l10n, coreL10n, JobRunner) {
  'use strict';

  // The id of the UI extension of the Markdown export format.
  const EXPORT_FORMAT_ID = 'org.xwiki.contrib.markdownexport.exportFormat';

  const modal = $(`
    <div class="modal markdown-export-modal" tabindex="-1" role="dialog" aria-labelledby="markdownExportModalTitle"
        data-backdrop="static" data-keyboard="false">
      <div class="modal-dialog" role="document">
        <div class="modal-content">
          <div class="modal-header">
            <button type="button" class="close" data-dismiss="modal">
              <span aria-hidden="true">&times;</span>
            </button>
            <h4 class="modal-title" id="markdownExportModalTitle">
              <span class="modal-title-icon"></span>
              <span class="modal-title-text"></span>
            </h4>
          </div>
          <div class="modal-body">
            <div class="ui-progress-background">
              <div class="ui-progress-bar green" role="progressbar" aria-labelledby="markdownExportModalTitle"
                aria-valuemin="0" aria-valuemax="100"></div>
            </div>
            <div class="markdown-export-message" aria-live="polite"></div>
            <div class="markdown-export-log"></div>
          </div>
          <div class="modal-footer">
            <a class="btn btn-primary markdown-export-download"></a>
            <button type="button" class="btn btn-default" data-dismiss="modal"></button>
          </div>
        </div>
      </div>
    </div>
  `).appendTo('body');
  modal.find('button.close').attr({
    'title': l10n['modal.close'],
    'aria-label': l10n['modal.close']
  });
  modal.find('.modal-title-text').text(l10n['title']);
  modal.find('.markdown-export-download').text(l10n['download']);
  // Fade only on hide, so that the modal replaces the Export modal without a transition.
  modal.on('shown.bs.modal', () => {
    modal.add('.modal-backdrop.in').addClass('fade');
  });

  // The export that runs in the modal, or null.
  let runningExport = null;

  const showMessage = (text, type) => {
    modal.find('.markdown-export-message').attr('class', `markdown-export-message box ${type}message`).text(text);
  };

  const showProgress = (offset) => {
    const percent = Math.round((offset || 0) * 100);
    modal.find('.ui-progress-bar').css('width', `${percent}%`).attr('aria-valuenow', percent);
  };

  const sendCancelRequest = async (exportToCancel) => {
    try {
      await $.post(exportToCancel.serviceURL, $.param({
        action: 'cancel',
        form_token: xwikiMeta.form_token,
        jobId: exportToCancel.jobId
      }, true));
    } catch (response) {
      // Unless the export has finished in the meantime.
      if (runningExport === exportToCancel) {
        exportToCancel.cancelRequested = false;
        exportToCancel.cancelFailed = true;
        showMessage(response.responseJSON?.error || l10n['cancelFailed'], 'error');
      }
    }
  };

  const onProgress = (job, currentExport) => {
    showProgress(job.progress.offset);
    if (currentExport.jobId === null) {
      currentExport.jobId = job.id;
      if (currentExport.cancelRequested) {
        // The export was canceled before it was started.
        sendCancelRequest(currentExport);
      }
    }
    // Keep showing that the export is being canceled, or that it couldn't be canceled.
    if (!currentExport.cancelRequested && !currentExport.cancelFailed) {
      // The exports run one after the other.
      showMessage(job.state === 'NONE' ? l10n['waiting'] : l10n['inProgress'], 'info');
    }
  };

  // The warnings and errors that the export logged, which the service renders with XWiki's log display, escaped.
  const showLog = (log) => {
    const logContainer = modal.find('.markdown-export-log').empty().toggle(!!log);
    if (log) {
      logContainer.append($('<p></p>').text(l10n.get('log.summary', log.errorCount.toLocaleString(),
        log.warningCount.toLocaleString())), log.html);
      if (!log.complete) {
        logContainer.append($('<p class="xHint"></p>').text(l10n.get('log.incomplete', log.size)));
      }
      // Lets XWiki's log display enhance the messages, e.g. show their stack traces on click.
      $(document).trigger('xwiki:dom:updated', {elements: logContainer.toArray()});
    }
  };

  const onFinished = (job, finishedExport) => {
    if (job?.state !== 'FINISHED') {
      // The job runner ends with any response that isn't a status, e.g. the login page once the session has expired.
      showMessage(l10n['requestFailed'], 'error');
      return;
    }
    showLog(job.log);
    if (job.canceled) {
      showMessage(l10n['finish.canceled'], 'warning');
    } else if (job.error) {
      showMessage(job.error, 'error');
    } else {
      showProgress(1);
      showMessage(job.log ? l10n['finish.problems'] : l10n['finish.success'], job.log ? 'warning' : 'success');
      modal.find('.markdown-export-download').attr('href', job.downloadURL).show();
      if (!finishedExport.cancelRequested) {
        // The file is sent as an attachment, so the browser downloads it without leaving the page.
        window.location.href = job.downloadURL;
      }
    }
  };

  const onFailure = (response) => {
    // The service answers errors with a message, other failures have none, e.g. network failures.
    showMessage(response.responseJSON?.error || l10n['requestFailed'], 'error');
  };

  const exportPages = async (serviceURL, selection, icon) => {
    modal.find('.modal-title-icon').empty().append(icon);
    modal.find('.markdown-export-download').hide();
    showLog(null);
    modal.find('.modal-footer .btn-default').text(coreL10n['cancel']);
    showProgress(0);
    showMessage(l10n['inProgress'], 'info');
    // Show without the fade transition, see above. Only the buttons close the modal (see its data attributes), since
    // closing it cancels the export.
    modal.removeClass('fade').modal('show');

    const currentExport = {serviceURL, jobId: null, cancelRequested: false, cancelFailed: false};
    runningExport = currentExport;
    const data = selection.concat([
      {name: 'action', value: 'export'},
      {name: 'form_token', value: xwikiMeta.form_token},
      // The pages are exported in the language in which they are displayed.
      {name: 'language', value: document.documentElement.getAttribute('lang') || ''}
    ]);
    const jobRunner = new JobRunner({
      createStatusRequest: jobId => ({
        url: serviceURL,
        data: $.param({jobId}, true)
      })
    });
    let job;
    try {
      // The job runner reports the progress only through the jQuery Deferred it returns.
      job = await jobRunner.run(serviceURL, data).progress(status => onProgress(status, currentExport));
    } catch (response) {
      onFailure(response);
      return;
    } finally {
      runningExport = null;
      modal.find('.modal-footer .btn-default').text(l10n['modal.close']);
    }
    onFinished(job, currentExport);
  };

  // Closing the modal cancels the running export. The modal stays open until the export is finished.
  modal.on('hide.bs.modal', event => {
    if (!runningExport) {
      return;
    }
    event.preventDefault();
    if (!runningExport.cancelRequested) {
      runningExport.cancelRequested = true;
      runningExport.cancelFailed = false;
      showMessage(l10n['canceling'], 'info');
      if (runningExport.jobId !== null) {
        sendCancelRequest(runningExport);
      }
    }
  });

  const switchToMarkdownExportModal = (event, previousModal, serviceURL, selection, icon) => {
    event.preventDefault();
    event.stopPropagation();
    // Show the modal only once the previous modal is hidden, which would otherwise undo some of the changes that
    // showing the modal makes, e.g. remove the modal-open CSS class from the body.
    previousModal.one('hidden.bs.modal', () => {
      previousModal.addClass('fade');
      exportPages(serviceURL, selection, icon);
    }).removeClass('fade').modal('hide');
  };

  // The current page, when it's a terminal page, for which the Export modal has no export tree.
  $('.xwiki-select.xwiki-export-formats').on('xwiki:select:updated', event => {
    const exportFormat = $(event.currentTarget).find('.xwiki-select-option-selected input[name=exportFormat]');
    if (exportFormat.val() === EXPORT_FORMAT_ID && !$('#exportTreeModal').length) {
      const icon = exportFormat.parent('.xwiki-select-option').find('.xwiki-select-option-icon').children().clone();
      switchToMarkdownExportModal(event, $('#exportModal'), exportFormat.attr('data-url'), [{
        name: 'pages',
        value: XWiki.Model.serialize(XWiki.currentDocument.documentReference)
      }], icon);
    }
  });

  // The pages selected in the export tree, which the export tree submits through a form.
  const exportTreeModal = $('#exportTreeModal').on('show.bs.modal', () => {
    const config = exportTreeModal.data('config');
    if (config.id === EXPORT_FORMAT_ID) {
      $(document).on('submit.markdownExport', 'form#export-modal-form', event => {
        switchToMarkdownExportModal(event, exportTreeModal, config.url, $(event.target).serializeArray(),
          config.icon.clone());
      });
    }
  }).on('hide.bs.modal', () => {
    $(document).off('submit.markdownExport');
  });
});
