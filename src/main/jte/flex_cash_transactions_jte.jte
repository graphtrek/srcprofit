@import co.grtk.srcprofit.dto.CostBasisPeriod
@import co.grtk.srcprofit.dto.FlexCashTransactionDto
@import java.time.LocalDate
@import java.util.List
@import java.util.Objects
@param List<FlexCashTransactionDto> cashTransactions


<div class="pagetitle">
    <h1>FLEX Cash Transactions</h1>
    <nav>
        <ol class="breadcrumb">
            <li class="breadcrumb-item"><a href="/">Home</a></li>
            <li class="breadcrumb-item active">FLEX Cash Transactions</li>
        </ol>
    </nav>
</div><!-- End Page Title -->

<section class="section dashboard">
    <div class="row">

        <!-- Left side columns -->
        <div class="col-lg-12">
            <div class="row">

                <!-- DataTable -->
                <div class="col-12">
                    <div class="card recent-sales overflow-auto">

                        <div class="card-body">
                            <h5 class="card-title">Cash Transactions<span></span></h5>

                            <div class="d-flex flex-wrap gap-2 mb-3">
                                <div id="cashPeriod" class="btn-group btn-group-sm" role="group" aria-label="Period">
                                    @for(CostBasisPeriod period : CostBasisPeriod.values())
                                        <%-- an empty data-from means the period has no start --%>
                                        <button type="button" class="btn ${period == CostBasisPeriod.ALL ? "btn-primary" : "btn-outline-primary"}"
                                                data-from="${period.start(LocalDate.now()) == null ? "" : period.start(LocalDate.now()).toString()}">${period.label()}</button>
                                    @endfor
                                </div>
                                <select id="cashType" class="form-select form-select-sm w-auto" aria-label="Type">
                                    <option value="">All types</option>
                                    @for(String type : cashTransactions.stream().map(FlexCashTransactionDto::getType).filter(Objects::nonNull).distinct().sorted().toList())
                                        <option value="${type}">${type}</option>
                                    @endfor
                                </select>
                                <select id="cashSymbol" class="form-select form-select-sm w-auto" aria-label="Symbol">
                                    <option value="">All symbols</option>
                                    @for(String symbol : cashTransactions.stream().map(FlexCashTransactionDto::getSymbol).filter(Objects::nonNull).distinct().sorted().toList())
                                        <option value="${symbol}">${symbol}</option>
                                    @endfor
                                </select>
                                <select id="cashCurrency" class="form-select form-select-sm w-auto" aria-label="Currency">
                                    <option value="">All currencies</option>
                                    @for(String currency : cashTransactions.stream().map(FlexCashTransactionDto::getCurrency).filter(Objects::nonNull).distinct().sorted().toList())
                                        <option value="${currency}">${currency}</option>
                                    @endfor
                                </select>
                            </div>

                            <table id="datatable" class="table table-striped">
                                <thead>
                                <tr>
                                    <th scope="col">Report Date</th>
                                    <th scope="col">Type</th>
                                    <th scope="col">Amount</th>
                                    <th scope="col">Currency</th>
                                    <th scope="col">USD</th>
                                    <th scope="col">Description</th>
                                    <th scope="col">Symbol</th>
                                </tr>
                                </thead>
                                <tbody>
                                @for(var txn : cashTransactions)
                                    <tr style="cursor: pointer;">
                                        <td>${txn.getReportDateStr()}</td>
                                        <td>${txn.getType()}</td>
                                        <td>${txn.getAmount()}</td>
                                        <td>${txn.getCurrency()}</td>
                                        <td>${txn.getAmountUsd() == null ? "" : txn.getAmountUsd().toPlainString()}</td>
                                        <td>${txn.getDescription()}</td>
                                        <td>${txn.getSymbol()}</td>
                                    </tr>
                                @endfor
                                </tbody>
                                <tfoot>
                                <tr>
                                    <th></th>
                                    <th class="text-end">Total:</th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                </tr>
                                </tfoot>
                            </table>

                        </div>

                    </div>
                </div>
                <!-- End DataTable -->

            </div>
        </div><!-- End Left side columns -->

    </div>
</section>

<script>
    $( document ).ready(function() {
        console.log( "FLEX Cash Transactions page ready!" );

        function formatAmount(amount, currency) {
            return new Intl.NumberFormat('en-US', {style: 'currency', currency: currency || 'USD'}).format(amount);
        }

        function datatable() {
            console.log('datatable init');

            const table = new DataTable('#datatable', {
                perPageSelect: [5, 10, 15, ["All", -1]],
                pageLength: -1,
                order: [[0, 'desc']], // Report Date column, descending (most recent first)
                // Format for display only, so sorting and the total use the exact amounts
                columnDefs: [{
                    targets: 2,
                    render: function (data, type, row) {
                        return type === 'display' ? formatAmount(data, row[3]) : data;
                    }
                }, {
                    targets: 4,
                    type: 'num',
                    render: function (data, type) {
                        // empty: no FX rate for this row
                        return type === 'display' && data !== '' ? formatAmount(data, 'USD') : data;
                    }
                }],
                footerCallback: function () {
                    var api = this.api();

                    // One total per currency, different currencies cannot be added up
                    const totals = {};
                    let usdTotal = 0;
                    let withoutRate = 0;
                    api.rows({search: 'applied'}).data().toArray().forEach(function (row) {
                        totals[row[3]] = (totals[row[3]] || 0) + (Number(row[2]) || 0);
                        usdTotal += Number(row[4]) || 0;
                        if (row[4] === '' && row[2] !== '') {
                            withoutRate++;
                        }
                    });

                    $(api.column(2).footer()).html(Object.keys(totals).sort()
                        .map(currency => '<strong>' + formatAmount(totals[currency], currency) + '</strong>')
                        .join('<br>'));
                    $(api.column(4).footer()).html('<strong>' + formatAmount(usdTotal, 'USD') + '</strong>'
                        + (withoutRate ? '<br><small>' + withoutRate + ' without FX rate</small>' : ''));
                }
            });

            // Period, type, symbol and currency filter, ISO dates compare as strings
            function applyFilters() {
                const from = $('#cashPeriod .btn-primary').data('from');
                const type = $('#cashType').val();
                const symbol = $('#cashSymbol').val();
                const currency = $('#cashCurrency').val();
                table.search.fixed('filters', (text, row) => (!from || row[0] >= from)
                    && (!type || row[1] === type)
                    && (!symbol || row[6] === symbol)
                    && (!currency || row[3] === currency));
                table.draw();
            }

            $('#cashPeriod button').on('click', function () {
                $(this).addClass('btn-primary').removeClass('btn-outline-primary')
                    .siblings().addClass('btn-outline-primary').removeClass('btn-primary');
                applyFilters();
            });
            $('#cashType, #cashSymbol, #cashCurrency').on('change', applyFilters);

            $('#datatable tbody').on( 'mouseenter', 'tr', function (e) {
                $(e.target).closest('tbody').children('tr').children('td').removeClass( 'highlight_row' );
                $(e.target).closest('tr').children('td:gt(1)').addClass( 'highlight_row' );
            });
        }

        datatable();
    });
</script>
